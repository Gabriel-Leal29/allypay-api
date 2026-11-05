# CLAUDE.md

Guia para agentes trabalhando neste repositório. Backend do **AllyPay** (TCC): app de controle de despesas compartilhadas.

## Stack

- **Spring Boot 4 / Java 17 / Gradle** (NÃO Maven — não existe `pom.xml`).
- **MySQL** (local 8.x; produção no Railway). `spring.jpa.hibernate.ddl-auto=update` (sem migrations).
- Spring Security + JWT próprio (sem `UserDetailsService`).

## Build e execução

```bash
./gradlew build            # compila + testes
./gradlew test             # só testes
./gradlew compileJava      # só compila (check rápido)
./gradlew bootRun --args='--spring.profiles.active=dev'   # roda em dev
```

- No deploy (Railway) os testes são pulados no build do Docker (`bootJar -x test`), porque o `@SpringBootTest contextLoads` exige banco.

## Rodando localmente

Infra via `docker-compose.yml` (MySQL + **SeaweedFS**, que simula o S3 em `localhost:8333`):

```bash
docker compose up -d            # tudo (se não houver MySQL local na 3306)
docker compose up -d seaweedfs  # só o S3 (quando já há MySQL local na 3306)
```

Rodar a app com o profile **`dev`** (`application-dev.properties` aponta o S3 pro SeaweedFS). Config local sensível vai no **`.env`** (carregado via `spring.config.import`, está no `.gitignore`; template em `.env.example`). Detalhes no `README.md`.

- `.env` é lido em formato de **propriedades**: caminhos do Windows usam `/` ou `\\` (a `\` é escape).

## Convenções

- **Comentários só para lógica não óbvia** — explique o *porquê*, nunca o óbvio. (Preferência forte do autor.)
- Código, nomes e mensagens de erro em **português**.
- O autor frequentemente **refatora o código no editor** entre as etapas: o **estado em disco é a fonte da verdade** — releia antes de assumir.
- Trabalho **incremental**: uma branch/etapa por vez, **commits pequenos**; o autor revisa aos poucos.
- Regras de negócio inválidas → `RegraNegocioException` (400), nunca 401 (o app trata 401 como token inválido e desloga).

## Segredos (crítico)

- **Nunca** comitar chaves AWS, senha de app do Gmail ou o JSON da service account do Firebase.
- Tudo por variável de ambiente com placeholder `${VAR:default}` no `application.properties` (nunca um segredo real após o `:`).
- O JSON do Firebase fica **fora do repo** (`FIREBASE_CREDENTIALS_PATH`) ou como conteúdo em `FIREBASE_CREDENTIALS_JSON` (hosts sem filesystem, ex.: Railway).
- Rotacionar segredo vazado = **revogar na fonte** (AWS IAM / Google Cloud / senhas de app do Gmail), não só trocar o valor no host.

## Arquitetura (resumo)

- **Auth:** access token JWT (~1h) + refresh opaco (hash SHA-256, ~30d, rotacionado a cada uso).
- **Idempotência:** header `Idempotency-Key` + constraint unique (captura `DataIntegrityViolationException`).
- **Rateio por despesa:** cada `Despesa` tem snapshot `@ManyToMany` dos participantes; `SaldoCalculator` calcula os saldos. Destravou a exclusão de conta.
- **Push (FCM):** regra publica evento → `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` → `FirebaseConfig`. Best-effort: degrada sem crashar se não configurado.
- **Foto de perfil:** upload passa **pela API** (sanitiza + redimensiona 256×256 + guard anti "decompression bomb"); leitura via **URL assinada (presigned GET)** no S3/SeaweedFS.
- **Grupos:** entrada por **convite com aceite** (`Convite`), não adição direta.

## Integrações opcionais

S3, Firebase e e-mail **degradam sem derrubar o boot** quando não configurados. Mantenha esse padrão ao mexer nelas.
