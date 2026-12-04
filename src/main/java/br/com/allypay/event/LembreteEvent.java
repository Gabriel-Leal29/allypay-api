package br.com.allypay.event;

import br.com.allypay.model.Usuario;

import java.math.BigDecimal;

public record LembreteEvent(
        Long grupoId,
        String grupoNome,
        String credorNome,
        BigDecimal valor,
        Usuario devedor
) {
}
