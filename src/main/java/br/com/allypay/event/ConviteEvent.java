package br.com.allypay.event;

import br.com.allypay.model.Usuario;

public record ConviteEvent(
        Long grupoId,
        String grupoNome,
        Long conviteId,
        String convidadoPorNome,
        Usuario convidado
) {
}
