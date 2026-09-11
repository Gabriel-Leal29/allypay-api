package br.com.allypay.event;

import br.com.allypay.model.Usuario;

import java.math.BigDecimal;

/**
 * Publicado quando um pagamento é registrado, para notificar o recebedor de que há um pagamento
 * aguardando a confirmação dele.
 */
public record PagamentoRegistradoEvent(
        Long grupoId,
        String grupoNome,
        Long pagamentoId,
        String pagadorNome,
        BigDecimal valor,
        Usuario recebedor
) {
}
