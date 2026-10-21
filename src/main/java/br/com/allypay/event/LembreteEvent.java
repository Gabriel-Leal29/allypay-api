package br.com.allypay.event;

import br.com.allypay.model.Usuario;

import java.math.BigDecimal;

/** Lembrete de dívida enviado: dispara o push para o devedor. O texto é montado no listener. */
public record LembreteEvent(
        Long grupoId,
        String grupoNome,
        String credorNome,
        BigDecimal valor,
        Usuario devedor
) {
}
