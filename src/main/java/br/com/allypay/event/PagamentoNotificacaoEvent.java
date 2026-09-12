package br.com.allypay.event;

import br.com.allypay.model.StatusPagamento;
import br.com.allypay.model.Usuario;

import java.math.BigDecimal;

/**
 * Publicado quando um pagamento muda de estado, para notificar a pessoa certa:
 * - CRIACAO (AGUARDANDO_CONFIRMACAO): avisa o recebedor que há algo a confirmar;
 * - CONFIRMADO/REJEITADO: avisa o pagador do desfecho.
 *
 * Carrega os dois nomes (pagador e recebedor) porque o texto varia conforme o tipo, e o
 * {@code destinatario} já vem escolhido conforme o evento (recebedor na criação, pagador no desfecho).
 */
public record PagamentoNotificacaoEvent(
        Long grupoId,
        String grupoNome,
        Long pagamentoId,
        String pagadorNome,
        String recebedorNome,
        BigDecimal valor,
        // recebedor quando é criacao; pagador quando é confirmacao/rejeicao
        Usuario destinatario,
        StatusPagamento tipoEvento
) {
}
