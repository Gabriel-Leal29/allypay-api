package br.com.allypay.listener;

import br.com.allypay.event.DespesaCriadaEvent;
import br.com.allypay.service.NotificacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DespesaNotificacaoListener {

    private final NotificacaoService notificacaoService;

    /**
     * Envia a notificação da nova despesa depois que a transação commitou (AFTER_COMMIT) — assim
     * nunca notifica algo que deu rollback. `fallbackExecution = true` cobre o caso em que a
     * publicação acontece sem uma transação ativa envolvendo a função (é o caso do DespesaService.criar,
     * onde o save() commita sozinho): sem isso, o listener seria ignorado.
     * `@Async` tira o envio (I/O de rede ao FCM) da thread da requisição, então a resposta HTTP não espera.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void aoCriarDespesa(DespesaCriadaEvent evento) {
        String titulo = "Nova despesa em " + evento.grupoNome();
        String corpo = evento.autorNome() + " adicionou \"" + evento.descricao()
                + "\" de " + formatarValor(evento.valor()) + ".";

        Map<String, String> dados = Map.of(
                "tipo", "despesa",
                "grupoId", String.valueOf(evento.grupoId())
        );

        notificacaoService.enviarParaUsuarios(evento.destinatarios(), titulo, corpo, dados);
    }

    private String formatarValor(BigDecimal valor) {
        return "R$ " + valor.toPlainString().replace('.', ',');
    }
}
