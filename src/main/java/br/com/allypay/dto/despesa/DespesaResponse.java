package br.com.allypay.dto.despesa;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;

import java.math.BigDecimal;

public record DespesaResponse(
        Long id,
        String descricao,
        BigDecimal valor,
        Long grupoId,
        String grupoNome,
        UsuarioResumoResponse pagoPor
) {
}