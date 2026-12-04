package br.com.allypay.event;

import br.com.allypay.model.StatusPagamento;
import br.com.allypay.model.Usuario;

import java.math.BigDecimal;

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
