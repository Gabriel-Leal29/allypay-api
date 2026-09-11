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

## 5. Mensagem de validação vem com o nome do campo e concatenada

`GlobalExceptionHandler.handleValidation` monta `"campo: mensagem"` e junta todas as violações:

```
"senhaNova: A nova senha é obrigatória.; senhaAtual: A senha atual é obrigatória.; senhaNova: A nova senha deve ter ao menos 6 caracteres."
```

Ilegível se chegar na UI, e contraditório (o mesmo campo aparece como "obrigatória" e "mínimo 6").
Hoje não aparece porque o app espelha as validações e barra antes de enviar — mas é uma rede de
proteção que depende das duas regras nunca divergirem. Prioridade baixa.

## 6. Excluir a conta — não existe

Exigência da Play Store se for publicado, e assunto de LGPD. Complicação real: o `SaldoCalculator`
divide o total pelo número de participantes, então **remover alguém muda a conta de todo mundo
retroativamente**. O padrão usual é anonimizar ("Usuário removido") em vez de apagar.

**Decidir:** implementar, ou assumir como limitação declarada.

## 7. Três endpoints que o app nunca chama + teste de divergência

`GET /dashboard` · `GET /grupos/{id}/resumo` · `GET /grupos/{id}/dividas`

O app refaz esses cálculos localmente para funcionar offline. O `CalculadoraResumo` do app foi
escrito espelhando o `SaldoCalculator` daqui, e a conferência mostra que batem:

| | API | App |
|---|---|---|
| Valor por pessoa | `total.divide(qtd, 2, HALF_UP)` | divisão de centavos inteiros meio-acima |
| Saldo | `pagou − porPessoa + quitouPago − quitouRecebido` | idêntico |
| Dívidas | credores/devedores por id, casados pelo menor valor (`GrupoService:207`) | mesmo algoritmo |

**Falta um teste provando que continuam batendo.** `src/test` tem só `AllypayApiApplicationTests` e
`GrupoServiceTest`. Uma mudança de arredondamento de um lado passa despercebida até a apresentação.

Casos a cobrir:

- **Divisão não exata:** R$ 10,00 para 3 → R$ 3,33 cada, e o centavo que sobra **não** é
  redistribuído por nenhum dos dois. Confirmar que perdem o centavo do mesmo jeito.
- **Empate na ordenação das dívidas:** dois credores com o mesmo valor.
- **Saldo exatamente zero:** a API usa `compareTo(BigDecimal.ZERO)` (ignora escala), o app usa
  inteiro. Devem concordar sobre quem entra em credores/devedores.

**Atenção:** o app inclui despesas ainda **pendentes de envio** no cálculo, então os dois divergem
de propósito enquanto a fila não esvaziou. A comparação só vale com tudo sincronizado.

**Este é o item de maior risco da lista** e não depende de nenhuma feature nova.

## 8. Cobertura de testes

Além do item 7, os pontos sem rede de proteção que mais importam são o `SaldoCalculator` (regra
central do trabalho), a rotação de refresh token em `AuthService` / `RefreshTokenService` — que
ficou mais complexa com o `revogarTodas` — e o fluxo de recuperação de senha
(`RecuperacaoSenhaService`: validade, limite de tentativas, hash).

## 9. E-mail de recuperação de senha em HTML (cosmético)

Hoje o `EmailService` manda o código como **texto puro** (`SimpleMailMessage`). Para deixar
apresentável: trocar por `MimeMessage` + `MimeMessageHelper` (`setText(html, true)`), com HTML e
**CSS inline** (clientes de e-mail ignoram `<style>`/CSS externo), o código de 6 dígitos em
destaque e a identidade visual do AllyPay. Opcional: template com Thymeleaf. Prioridade baixa.

## 10. Centralizar os mappers no package `mapper` (refactor)

Hoje cada service tem seu próprio `toResponse`/`toDespesaResponse` privado espalhado. Começamos a
centralizar com o `UsuarioResumoMapper` (em `br.com.allypay.mapper`) — a ideia é **mover os demais
mapeamentos entidade → DTO pra lá também**, cada um num mapper `@Component` reutilizável, deixando
os services só com regra de negócio.

Espalhados hoje:

| Mapper privado | Onde está | Vira DTO |
|---|---|---|
| `toResponse` | `GrupoService` | `GrupoResponse` |
| mapeamento inline | `GrupoService.obterResumo` | `ResumoGrupoResponse` / `ParticipanteResumoResponse` |
| mapeamento inline | `GrupoService.calcularDividas` | `DividaResponse` |
| `toResponse` | `PagamentoService` | `PagamentoResponse` |
| `toResponse` | `DespesaService` | `DespesaResponse` |
| `toDespesaResponse` + inline | `DashboardService` | `DashboardResponse` / `DespesaResponse` |
| `toResponse` | `UsuarioService` | `PerfilResponse` |

Detalhe: o `UsuarioService.toResponse` **duplica** a lógica de gerar a `fotoUrl` assinada que já
existe no `UsuarioResumoMapper` (mesmo `@Value` de validade + `gerarUrlLeitura`). Ao centralizar,
extrair isso pra um único ponto (o mapper ou um helper no `S3Service`) e os dois passam a reusar.
Refactor puro — sem mudança de contrato pro app. Prioridade baixa.

**Fazer depois do item 9** (melhorar o e-mail de redefinição de senha).

## 11. Notificação push também em pagamentos

**Feito:**
- ✅ **Criação de despesa** → notifica os demais membros (`DespesaCriadaEvent` → `DespesaNotificacaoListener`).
- ✅ **Pagamento registrado** → notifica o **recebedor** que há um pagamento aguardando confirmação
  (`PagamentoRegistradoEvent` → `PagamentoNotificacaoListener`).

**Falta:**
- ⏳ **Pagamento confirmado/rejeitado** → notificar o **pagador** do desfecho. O `alterarStatusPeloRecebedor`
  (em `PagamentoService`) é o ponto: publicar um evento (ex.: `PagamentoStatusAlteradoEvent`) quando o status
  muda para `CONFIRMADO`/`REJEITADO`, e um listener notifica `pagamento.getPagador()`. Cuidado: **não** notificar
  no caminho idempotente (quando `atual == alvo`, nada mudou) — só quando houve transição de verdade.

A infra está pronta e é reutilizável: mesmo molde (`AFTER_COMMIT` + `@Async`, best-effort), destinatário único
(`List.of(pagador)`), com `data` contendo `tipo`, `grupoId`, `pagamentoId`. Lembrar de atualizar o handoff do
front (`notificacoes-push-fcm-frontend.md`) com o novo caso.

**Ideia menor de refactor (quando pegar o item 10):** o `formatarValor` está duplicado nos dois listeners
(`DespesaNotificacaoListener` e `PagamentoNotificacaoListener`) — extrair pra um helper compartilhado.

---

## O que **não** muda

O app está satisfeito com o contrato atual de `/auth/*`, `/grupos`, `/grupos/{id}/despesas`,
`/grupos/{id}/pagamentos` e `/grupos/{id}/participantes`. O padrão de erro (`ApiErrorResponse` com
`message` em pt-BR) é consumido direto na UI. A distinção **401** (não autenticado → o app tenta
refresh) × **403** (sem permissão → mostra mensagem e **não** desloga) está correta e o app depende
dela: **não trocar os códigos.**

## Ordem sugerida

1. **Item 7** — o teste de divergência local × servidor. Não depende de nada e é o de maior risco.
2. **Item 6** — excluir conta: implementar (anonimizando) ou declarar como limitação no TCC.
3. **Item 8** — cobertura de testes (SaldoCalculator, rotação de refresh, recuperação de senha).
4. **Item 5** — polimento da mensagem de validação (baixa prioridade).
5. **Item 9** — e-mail de recuperação em HTML (cosmético).
6. **Item 10** — centralizar os mappers no package `mapper` (refactor, depois do item 9).
7. **Item 11** — push em pagamentos (recebedor ao registrar; pagador ao confirmar/rejeitar).
