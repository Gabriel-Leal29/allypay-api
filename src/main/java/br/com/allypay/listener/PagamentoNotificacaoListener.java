package br.com.allypay.listener;

import br.com.allypay.event.PagamentoNotificacaoEvent;
import br.com.allypay.model.StatusPagamento;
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
     * Notifica o destinatario após o commit do registro do pagamento (AFTER_COMMIT + fallbackExecution,
     * mesmo motivo do listener de despesa: o registrar não é @Transactional, o save() commita sozinho).
     * @Async tira o envio ao FCM da thread da requisição.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void aoRegistrarPagamento(PagamentoNotificacaoEvent evento) {
        String titulo = "";
        String corpo = "";

        switch (evento.tipoEvento()) {
            case AGUARDANDO_CONFIRMACAO:
                // Vai para o recebedor: quem registrou (o pagador) é o "ator" do texto.
                titulo = "Pagamento aguardando confirmação";
                corpo = evento.pagadorNome() + " registrou um pagamento de "
                        + formatarValor(evento.valor()) + " para você. Confirme se recebeu.";
                break;

            case CONFIRMADO:
                // Vai para o pagador: quem confirmou o recebimento é o recebedor.
                titulo = "Pagamento confirmado";
                corpo = evento.recebedorNome() + " confirmou o recebimento do pagamento de "
                        + formatarValor(evento.valor()) + ".";
                break;

            case REJEITADO:
                // Vai para o pagador: quem rejeitou é o recebedor.
                titulo = "Pagamento rejeitado";
                corpo = evento.recebedorNome() + " rejeitou o recebimento do pagamento de "
                        + formatarValor(evento.valor()) + ".";
                break;

            default:
                // Status sem notificação definida: não envia nada.
                return;
        }

        Map<String, String> dados = Map.of(
                "tipo", "pagamento",
                "grupoId", String.valueOf(evento.grupoId()),
                "pagamentoId", String.valueOf(evento.pagamentoId())
        );

        notificacaoService.enviarParaUsuarios(List.of(evento.destinatario()), titulo, corpo, dados);
    }

    private String formatarValor(BigDecimal valor) {
        return "R$ " + valor.toPlainString().replace('.', ',');
    }
}
