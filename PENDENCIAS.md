# AllyPay API — Pendências

Levantamento de **29/08/2026**, atualizado em **05/09/2026**, cruzando o código desta API com o do
app Flutter (`C:\Users\gabriel\Desktop\allypay_app`). Existe um documento espelho no projeto do app
com as pendências que são só de front.

## Como o app consome esta API (contexto)

O app é **offline-first**: grava em SQLite local (drift) e sobe para a API depois, por uma fila de
sincronização, usando `Idempotency-Key` nas criações. Isso vale para **grupos, despesas e
pagamentos** — e **não** vale para os dados do usuário, que são só online por decisão do projeto.

Consumo atual: `/auth/*` (login, register, refresh, logout, esqueci-senha, redefinir-senha),
`/me` (PUT, PUT /senha, POST /foto, DELETE /foto), `/grupos`, `/grupos/{id}/despesas`,
`/grupos/{id}/pagamentos`, `/grupos/{id}/participantes`.

`GET /me` continua **não** sendo chamado pelo app (ele monta o usuário a partir do `AuthSession` de
`/auth/login` e `/auth/refresh`), mas **deve continuar existindo** — é a base do `PUT /me` e some
junto com o `UsuarioController` se for apagado.

---

# ✅ Implementado (app e API, testado ponta a ponta)

## 1. `PUT /me` — editar o nome

Corpo `{nome}` → 200 com `PerfilResponse`. Validação `@NotBlank` + `@Size(2..100)`.
E-mail é imutável e ignorado se enviado. **Fechado.**

## 2. `PUT /me/senha` — trocar a senha

Corpo `{senhaAtual, senhaNova}` → 204. Senha atual errada devolve **400** via
`RegraNegocioException` (nunca 401 — o app trataria 401 como token inválido e mandaria pro login).
Revoga todas as sessões. **Fechado.**

Do lado do app: depois do 204 a tela mostra um diálogo explicando que todas as sessões foram
encerradas e só então desloga. Sem isso o usuário seria expulso sem entender, ou — pior — seguiria
usando o app por até 1h com o access token ainda válido.

## 3. Foto de perfil

`POST /me/foto` (multipart, campo `foto`) → 200 com `PerfilResponse` já com a `fotoUrl` nova ·
`DELETE /me/foto` → 204 idempotente · S3 + presigned URL de ~60 min. **Fechado.**

Sem S3 configurado, o upload responde **400** (`RegraNegocioException` checada em `validarImagem`
antes do envio) — o `estaConfigurado()` é verificado primeiro, então não vaza o 500 do
`IllegalStateException`.

### ⚠️ O app agora depende de um detalhe do contrato de `/auth/refresh`

A `fotoUrl` é assinada e expira em ~60 min — o mesmo prazo do access token. O app fazia o refresh
automático guardando **só os tokens** e descartando o `usuario` da resposta, o que fazia o avatar
quebrar depois de uma hora de sessão.

Isso foi consertado no app (o interceptor propaga o usuário renovado). **Consequência para a API:
o campo `usuario` na resposta de `/auth/refresh` passou a ser funcional, não decorativo.** Se ele
for removido ou parar de trazer a `fotoUrl`, a foto volta a apodrecer no meio da sessão.

## 4. Recuperação de senha — "esqueci minha senha"

`POST /auth/esqueci-senha` `{email}` → **204 sempre** (não revela se o e-mail existe) ·
`POST /auth/redefinir-senha` `{email, codigo, senhaNova}` → **204**. **Fechado.**

Código de **6 dígitos** enviado por e-mail (Gmail SMTP), guardado **hasheado** (SHA-256), com
**validade de 8 min** e **máximo de 5 tentativas** (anti-força-bruta). Erros usam mensagem genérica
("Código inválido ou expirado"). No sucesso, troca a senha e **revoga todas as sessões**.

Detalhe técnico: o contador de tentativas é incrementado numa **transação separada**
(`REQUIRES_NEW` no `TentativaRecuperacaoService`), para não ser desfeito pelo rollback do `throw`
no `redefinir`. Do lado do app: 2 telas (pedir código / redefinir) e, depois do 204 do redefinir,
manda pro login (sessões revogadas). Sem `Idempotency-Key` (é online).

---

# Pendências

## 5. Mensagem de validação — ✅ concluído

`GlobalExceptionHandler.handleValidation` agora monta **uma mensagem por campo** (a primeira),
**sem o nome do campo** e **sem repetir** mensagens contraditórias do mesmo campo, juntando as frases
com espaço. Ex.: em vez de `"senhaNova: A nova senha é obrigatória.; senhaAtual: ...; senhaNova: ..."`
sai `"A senha atual é obrigatória. A nova senha é obrigatória."`. Fallback `"Dados inválidos."` se
não houver erro de campo. Legível caso chegue direto na UI.

## 6. Excluir a conta — ✅ concluído

`DELETE /me` (exige a senha atual) → **204**. Soft delete + anonimização (`ContaService`):

- **Anonimiza:** `nome`→"Usuário excluído", `email`→sentinela única (`excluido+<id>@allypay.local`),
  `senha`→hash aleatório, `fotoChave`→null (+ remove do S3, best-effort), `ativo`→`false`.
- **Corta acesso/contato:** revoga refresh tokens, apaga tokens de push (FCM) e códigos de recuperação.
- **Bloqueio de login inativo** nas três portas: `AuthService.login`, `AuthService.refresh` e o
  `JwtAuthFilter` (barra o access token que ainda não expirou → 401). Mensagem sempre genérica.
- **Rateio:** o registro do usuário permanece (as despesas antigas guardam o snapshot dele, o
  rateio dos outros não muda). Despesas **novas** filtram só `ativo`, então o excluído não vira
  fatia fantasma. Aproveita o modelo de rateio por despesa (PR #12) — era o que destravava isto.
- **Posse de grupo:** se o excluído era dono, a posse passa ao membro ativo mais antigo (menor `id`);
  sem outro ativo, o grupo é encerrado.

Front: handoff em `excluir-conta-frontend.md` (limpar sessão + banco local no 204, "Usuário excluído"
nas listas, troca de dono/grupo sumido). **Pendente de submissão (não é código):** a Play Store
também exige uma **página web pública** descrevendo a exclusão.

## 7. Divergência de cálculo API × app — testes no backend ✅

> ⚠️ **O modelo de cálculo mudou.** Antes o saldo era `total ÷ nº de participantes atuais`. Agora é
> **rateio por despesa**: cada `Despesa` guarda um snapshot de quem a divide (membros do grupo na
> criação), e o saldo soma a fatia de cada um por despesa. Isso resolve entrada/saída de membro sem
> mexer no histórico. (Feito no refactor "Rateio por participantes de cada despesa", PR #12.)

Endpoints que o app recalcula localmente (offline): `GET /dashboard` · `GET /grupos/{id}/resumo` ·
`GET /grupos/{id}/dividas`.

**Lado backend — coberto por testes** (`SaldoCalculatorTest` + `GrupoServiceTest`):
- **Divisão não exata:** os devedores pagam a fatia HALF_UP e quem pagou fica com o resto, absorvendo
  a diferença. R$ 10,00 entre 3 → devedores 3,33, pagador 3,34 (recebe 6,66); R$ 20,00 entre 3 →
  devedores 6,67, pagador 6,66. A soma dos saldos dá **zero**, então o grupo quita até o último centavo.
- **Despesa só divide entre os participantes do snapshot** (quem não participou não deve).
- **Só pagamentos `CONFIRMADO` abatem** a dívida.

**Lado app — pendente (não dá pra testar aqui):** o `CalculadoraResumo` do app precisa **espelhar a
nova lógica** (rateio por despesa, mesmo arredondamento HALF_UP por despesa) e passar a guardar o
`participantesIds` de cada despesa. Contrato e algoritmo estão no handoff
`rateio-por-despesa-frontend.md`. **É o maior risco de divergência** — conferir com o exemplo de lá.

**Atenção:** o app inclui despesas ainda **pendentes de envio** no cálculo, então os dois divergem
de propósito enquanto a fila não esvaziou. A comparação só vale com tudo sincronizado.

## 8. Cobertura de testes — ✅ concluído

- ✅ `SaldoCalculator` (regra central) — `SaldoCalculatorTest` (rateio por despesa, residual de
  arredondamento, só CONFIRMADO abate, `dividaMaxima` do acerto com conta excluída) + `GrupoServiceTest`.
- ✅ Rotação de refresh token — `RefreshTokenServiceTest` (guarda hash e não o token cru, validar
  aceita/expira/não-encontrado, `revogarTodas`, logout idempotente) + `AuthServiceTest` (login ok,
  e-mail/senha inválidos, **conta inativa bloqueada** no login e no refresh, **refresh rotaciona**
  revogando o token usado, register salva com senha codificada).
- ✅ Fluxo de recuperação de senha — `RecuperacaoSenhaServiceTest` (não revela conta inexistente,
  guarda hash + validade de 8 min, fluxo completo com o código do e-mail, expirado, limite de
  tentativas, código errado conta a falha via transação à parte).

São testes unitários com Mockito (sem banco), no mesmo molde do `GrupoServiceTest`.

## 9. E-mail de recuperação de senha em HTML — ✅ concluído

O `EmailService` passou a enviar `MimeMessage` (`MimeMessageHelper`, multipart) com **HTML + CSS
inline** (layout em tabela, código de 6 dígitos em destaque, identidade AllyPay) e **texto puro como
fallback** (`setText(textoPuro, html)` → multipart/alternative, pra cliente sem HTML). A cor de marca
está num único ponto no template (`#16a34a`) — fácil de trocar pela oficial. Falha de envio vira
`IllegalStateException` (infra), sem vazar detalhe pro usuário.

## 10. Centralizar os mappers no package `mapper` (refactor) — ✅ concluído

Mapeamentos entidade → DTO puros agora vivem em `br.com.allypay.mapper`, cada um num `@Component`
reutilizável; os services delegam num `toResponse` fininho.

- `FotoPerfilResolver` — ponto único da `fotoUrl` assinada (matou a duplicação entre
  `UsuarioResumoMapper` e `UsuarioService`).
- `DespesaMapper` — `Despesa → DespesaResponse` (reusado por `DespesaService` **e** `DashboardService`,
  matou a duplicação do mapeamento).
- `PagamentoMapper` — `Pagamento → PagamentoResponse`.
- `GrupoMapper` — `Grupo → GrupoResponse`.

**Ficou de propósito nos services** (não é mapeamento puro, e sim resultado computado): os
`ResumoGrupoResponse`/`ParticipanteResumoResponse` (`obterResumo`), `DividaResponse`
(`calcularDividas`) e o `DashboardResponse` — eles combinam valores calculados (saldo, totalPago),
então continuam montados na regra de negócio, usando o `UsuarioResumoMapper` para a parte de usuário.

✅ **Resolvido também:** o `formatarValor`, antes duplicado nos dois listeners de notificação, virou
`br.com.allypay.util.FormatadorMoeda.reais(...)` — ponto único.

## 11. Notificação push também em pagamentos — ✅ concluído

- ✅ **Criação de despesa** → notifica os demais membros (`DespesaCriadaEvent` → `DespesaNotificacaoListener`).
- ✅ **Pagamento registrado** → notifica o **recebedor** que há um pagamento aguardando confirmação.
- ✅ **Pagamento confirmado/rejeitado** → notifica o **pagador** do desfecho.

Os três casos de pagamento passam por um único `PagamentoNotificacaoEvent` (discriminado pelo
`StatusPagamento`) → `PagamentoNotificacaoListener` (`switch` por status). O `PagamentoService.publicarPagamento`
escolhe o destinatário conforme o estado: **recebedor** na criação, **pagador** no desfecho. Publicado só na
transição real (o caminho idempotente `atual == alvo` sai antes, sem notificar). Mesmo molde de sempre
(`AFTER_COMMIT` + `@Async`, best-effort), `data` com `tipo`/`grupoId`/`pagamentoId`.

✅ O `formatarValor` duplicado nos dois listeners foi extraído para `util.FormatadorMoeda` (ver item 5).

---

## O que **não** muda

O contrato de `/auth/*`, `/grupos`, `/grupos/{id}/despesas` e `/grupos/{id}/pagamentos` segue estável.
O padrão de erro (`ApiErrorResponse` com `message` em pt-BR) é consumido direto na UI. A distinção
**401** (não autenticado → o app tenta refresh) × **403** (sem permissão → mostra mensagem e **não**
desloga) está correta e o app depende dela: **não trocar os códigos.**

> ⚠️ **Mudou (ver "Pós-deploy" abaixo):** o `POST /grupos/{id}/participantes` (adicionar direto) foi
> **removido** e virou o **fluxo de convite** — o front precisa migrar.

## Pós-deploy (evolução depois que a API foi pra produção)

A API está **em produção no Railway** (`https://allypay-api-production.up.railway.app`). Depois do deploy:

- ✅ **Lembrete de dívida** — `POST /grupos/{id}/lembretes`: push amigável do credor pro devedor,
  validação de dívida real e **limite de 1/dia** por par (429 + `Retry-After`). Handoff
  `lembrete`/`convite`... ver `Informacoes claude de chat`.
- ✅ **Deploy (Railway)** — Dockerfile (`bootJar -x test`), `server.port=${PORT}`, MySQL gerenciado, e
  integrações ligadas por **env var**: Firebase (`FIREBASE_CREDENTIALS_JSON`, conteúdo do JSON), S3
  (`APP_AWS_*`), e-mail (`EMAIL_DE_ENVIO`/`SENHA_ENVIO_APP`). Todas degradam sem crashar.
- ✅ **Convite para grupo** — substitui o "adicionar participante direto" (falha de consentimento):
  dono convida → push → convidado **aceita/recusa**. **Front precisa migrar** — handoff
  `convite-para-grupo-frontend.md`.
- ✅ **Hardening do upload de foto** — guard de dimensões (`ImageReader`, teto ~40 MP) **antes** de
  decodificar: fecha um **DoS por "decompression bomb"**. Coberto por teste.
- ✅ **Resposta a incidente de segurança** — vazamento de credenciais no host → API fora do ar,
  **revogação na fonte** + rotação (AWS, Firebase, JWT, e-mail), verificação. O repo nunca conteve segredo.

## O que falta
- **Fora de código:** página web pública de exclusão de conta (submissão Play Store — ver item 6).
- **Front:** migrar pro **fluxo de convite** (o `participantes` direto foi removido).
- **Opcional (cosmético):** limpar o warning do usuário padrão do Spring Security (não é usado; auth é JWT).

Concluídos (código original): **5–11** (ver acima), mais os itens de **pós-deploy**. Não há pendência
de código crítica. Do item 7, o lado **app** (espelhar o cálculo) segue como trabalho do front.
