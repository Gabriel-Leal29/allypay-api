package br.com.allypay.listener;

import br.com.allypay.event.PagamentoRegistradoEvent;
import br.com.allypay.service.NotificacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class PagamentoNotificacaoListener {

    private final NotificacaoService notificacaoService;

    /**
     * Notifica o recebedor após o commit do registro do pagamento (AFTER_COMMIT + fallbackExecution,
     * mesmo motivo do listener de despesa: o registrar não é @Transactional, o save() commita sozinho).
     * @Async tira o envio ao FCM da thread da requisição.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void aoRegistrarPagamento(PagamentoRegistradoEvent evento) {
        String titulo = "Pagamento aguardando confirmação";
        String corpo = evento.pagadorNome() + " registrou um pagamento de "
                + formatarValor(evento.valor()) + " para você. Confirme se recebeu.";

        Map<String, String> dados = Map.of(
                "tipo", "pagamento",
                "grupoId", String.valueOf(evento.grupoId()),
                "pagamentoId", String.valueOf(evento.pagamentoId())
        );

        notificacaoService.enviarParaUsuarios(List.of(evento.recebedor()), titulo, corpo, dados);
    }

    private String formatarValor(BigDecimal valor) {
        return "R$ " + valor.toPlainString().replace('.', ',');
    }
}
