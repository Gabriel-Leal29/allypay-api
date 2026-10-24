package br.com.allypay.event;

import br.com.allypay.model.Usuario;

/** Convite criado: dispara o push para o convidado. O texto é montado no listener. */
public record ConviteEvent(
        Long grupoId,
        String grupoNome,
        Long conviteId,
        String convidadoPorNome,
        Usuario convidado
) {
}
