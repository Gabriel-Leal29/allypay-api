# AllyPay API

Backend do **AllyPay**, um app de controle de despesas compartilhadas: amigos, casais e repúblicas registram gastos em grupo e o app calcula quem deve quanto para quem.

Projeto desenvolvido como **Trabalho de Conclusão de Curso (TCC)**. Este repositório contém só a API; o cliente é um app mobile em Flutter.

## Funcionalidades

- **Contas:** cadastro, login, edição de perfil, troca de senha e exclusão de conta.
- **Recuperação de senha** por código de 6 dígitos enviado por e-mail (expira em 8 min, máximo de 5 tentativas).
- **Foto de perfil** armazenada no S3, servida por URL assinada temporária.
- **Grupos** com entrada por **convite** (o convidado aceita ou recusa).
- **Despesas** com rateio entre os participantes escolhidos em cada despesa.
- **Saldos e dívidas:** cálculo de quanto cada um deve e para quem, com arredondamento em centavos.
- **Pagamentos** entre membros, com confirmação ou rejeição por quem recebe.
- **Lembretes** de cobrança (limitados a um por pessoa por dia).
- **Dashboard** com o resumo do usuário em todos os grupos.
- **Notificações push** (Firebase Cloud Messaging) para convites, despesas, pagamentos e lembretes.

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem / framework | Java 17, Spring Boot 4 |
| Build | Gradle |
| Banco | MySQL 8 (Spring Data JPA / Hibernate) |
| Segurança | Spring Security + JWT |
| Armazenamento de arquivos | AWS S3 (SeaweedFS em desenvolvimento) |
| Notificações | Firebase Cloud Messaging |
| Documentação da API | springdoc-openapi (Swagger UI) |
| Deploy | Docker no Railway |

## Decisões de arquitetura

- **Autenticação:** access token JWT de curta duração (~1h) + refresh token opaco (~30 dias), guardado como hash SHA-256 e **rotacionado a cada uso**. Trocar ou redefinir a senha revoga todas as sessões.
- **Idempotência:** as criações aceitam o header `Idempotency-Key`. Uma constraint única no banco garante que reenvios (ex.: o app reenviando após perda de conexão) não dupliquem registros.
- **Rateio por despesa:** cada despesa guarda um snapshot dos participantes no momento em que foi criada. Assim, a saída de um membro não altera despesas antigas, e o saldo é recalculado a partir desses snapshots.
- **Push assíncrono e best-effort:** a regra de negócio publica um evento; o envio acontece depois do commit da transação, em outra thread. Falha no envio nunca desfaz a operação.
- **Upload seguro de imagem:** a foto passa pela API, que valida o tipo, redimensiona para 256×256 e protege contra *decompression bombs* antes de enviar ao S3.
- **Integrações opcionais:** S3, Firebase e e-mail são desligados automaticamente quando não configurados. A API sobe e funciona sem eles.
- **Erros:** regras de negócio inválidas respondem **400** com mensagem em português; **401** fica reservado para token inválido.

## Estrutura

```
src/main/java/br/com/allypay/
├── config/       # Segurança, OpenAPI, Firebase, execução assíncrona
├── controller/   # Endpoints REST
├── dto/          # Requests e responses
├── event/        # Eventos de domínio (disparam as notificações)
├── exception/    # Exceções e tratamento global de erros
├── listener/     # Ouvintes dos eventos (envio de push)
├── mapper/       # Conversão entidade ↔ DTO
├── model/        # Entidades JPA
├── repository/   # Spring Data
├── security/     # JWT e filtro de autenticação
├── service/      # Regras de negócio
├── util/         # Utilitários (ex.: formatação de moeda)
└── validation/   # Validações customizadas
```

## Endpoints

A documentação completa e interativa fica no **Swagger UI**, em `http://localhost:8080/swagger-ui/index.html` com a API rodando. Resumo:

| Recurso | Rotas |
|---|---|
| Autenticação | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/esqueci-senha`, `/auth/redefinir-senha` |
| Perfil | `GET/PUT/DELETE /me`, `PUT /me/senha`, `POST/DELETE /me/foto` |
| Dispositivos (push) | `/me/dispositivos` |
| Grupos | `/grupos`, `/grupos/{id}`, `/grupos/{id}/resumo`, `/grupos/{id}/dividas`, `/grupos/{id}/participantes/{usuarioId}` |
| Convites | `POST /grupos/{id}/convites`, `GET /me/convites`, `POST /me/convites/{id}/aceitar` e `/recusar` |
| Despesas | `/grupos/{id}/despesas` |
| Pagamentos | `/grupos/{id}/pagamentos`, `POST .../{pagamentoId}/confirmar` e `/rejeitar` |
| Lembretes | `/grupos/{id}/lembretes` |
| Dashboard | `GET /dashboard` |

## Rodando localmente

Pré-requisitos: **JDK 17** e **Docker**.

### 1. Infraestrutura (banco + S3 local)

O `docker-compose.yml` sobe o **MySQL** e o **SeaweedFS** (simulador do S3, API compatível em `localhost:8333`).

```bash
docker compose up -d             # MySQL + SeaweedFS
docker compose up -d seaweedfs   # só o S3, se você já tem um MySQL local na 3306
```

### 2. Configuração

Copie o template e preencha só o que for usar (tudo é opcional para subir a API):

```bash
cp .env.example .env
```

O `.env` é carregado automaticamente e **não é versionado**. Por estar em formato de propriedades, caminhos do Windows usam `/` ou `\\`.

| Variável | Para quê |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Banco (os padrões batem com o `docker-compose.yml`) |
| `JWT_SECRET` | Chave de assinatura do JWT (Base64). **Obrigatória em produção** |
| `EMAIL_DE_ENVIO`, `SENHA_ENVIO_APP` | Gmail + senha de app, para a recuperação de senha |
| `FIREBASE_CREDENTIALS_PATH` ou `FIREBASE_CREDENTIALS_JSON` | Service account do Firebase (caminho do arquivo ou o conteúdo do JSON) |
| `APP_AWS_ACCESS_KEY`, `APP_AWS_SECRET_KEY`, `APP_AWS_BUCKET`, `APP_AWS_REGION` | S3 de produção |
| `CORS_ALLOWED_ORIGINS` | Origens permitidas, separadas por vírgula |

> Em desenvolvimento **não** preencha as variáveis `APP_AWS_*` com credenciais reais: o profile `dev` já aponta o S3 para o SeaweedFS local.

### 3. Aplicação

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

Ou defina `SPRING_PROFILES_ACTIVE=dev` no ambiente / na configuração da IDE. A API sobe em `http://localhost:8080`.

### Testando de um celular ou emulador

A URL assinada da foto carrega o host do endpoint do S3, então `localhost:8333` só funciona na própria máquina. Para outro aparelho, sobreponha o endpoint:

```bash
APP_AWS_ENDPOINT=http://10.0.2.2:8333       # emulador Android
APP_AWS_ENDPOINT=http://192.168.0.10:8333   # aparelho na mesma rede (IP da sua máquina)
```

Os arquivos gravados no S3 local podem ser vistos pelo Filer do SeaweedFS em http://localhost:8888.

## Testes

```bash
./gradlew test
```

O teste `contextLoads` precisa do MySQL rodando.

## Deploy

O `Dockerfile` faz o build em duas etapas (JDK para compilar, JRE para rodar) e pula os testes no build da imagem. Em produção, toda a configuração vem de variáveis de ambiente; com `APP_AWS_ENDPOINT` vazio a API usa o S3 real da AWS.

## Autor

**Gabriel Leal** — [GitHub](https://github.com/Gabriel-Leal29)
