# AllyPay API

Backend (Spring Boot 4 / Java 17 / MySQL) do AllyPay — app de controle de despesas compartilhadas.

## Rodando localmente

Pré-requisitos: JDK 17 e Docker.

### 1. Infraestrutura (banco + S3 local)

O `docker-compose.yml` sobe o **MySQL** e o **SeaweedFS** (simulador do S3, API S3-compatível em `localhost:8333`).

- Sem MySQL próprio na porta 3306 — sobe tudo:
  ```bash
  docker compose up -d
  ```
- Já usa um **MySQL local** na 3306 — sobe só o S3 (evita conflito de porta):
  ```bash
  docker compose up -d seaweedfs
  ```

### 2. Aplicação (profile `dev`)

O profile `dev` (`application-dev.properties`) aponta o S3 para o SeaweedFS. Rode com ele ativo:

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

Ou defina `SPRING_PROFILES_ACTIVE=dev` no ambiente / na configuração de run da IDE.

### Configuração via `.env`

Para e-mail, Firebase e afins em dev, copie o template e preencha:

```bash
cp .env.example .env
```

O `.env` é carregado automaticamente (`spring.config.import` em `application.properties`) e **não é versionado**. As chaves em MAIÚSCULO alimentam os placeholders `${...}` do `application.properties`.

> **Não** coloque `APP_AWS_ACCESS_KEY`, `APP_AWS_SECRET_KEY` nem `APP_AWS_BUCKET` apontando para a AWS real — isso faria a app usar o S3 de produção. Em dev o profile `dev` já aponta o S3 para o SeaweedFS local.

### Testando de um celular/emulador

A URL assinada da foto carrega o host do endpoint, então `localhost:8333` só resolve na própria máquina. Para acessar de outro aparelho, sobreponha o endpoint com uma env apontando para um host alcançável:

```bash
# Emulador Android:
APP_AWS_ENDPOINT=http://10.0.2.2:8333
# Aparelho físico na mesma rede (troque pelo IP da sua máquina):
APP_AWS_ENDPOINT=http://192.168.0.10:8333
```

### Inspecionar os arquivos do S3 local

O Filer do SeaweedFS fica em http://localhost:8888 (navegar pelos objetos gravados).

## Produção

Em produção (Railway) os valores vêm por variável de ambiente; `APP_AWS_ENDPOINT` fica em branco, então a app usa a **AWS S3 real**. Detalhes em `PENDENCIAS.md` e na documentação do TCC.
