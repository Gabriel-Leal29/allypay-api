package br.com.allypay.event;

import br.com.allypay.model.Usuario;

import java.math.BigDecimal;
import java.util.List;

public record DespesaCriadaEvent(
        Long grupoId,
        String grupoNome,
        String autorNome,
        String descricao,
        BigDecimal valor,
        List<Usuario> destinatarios
) {
}
