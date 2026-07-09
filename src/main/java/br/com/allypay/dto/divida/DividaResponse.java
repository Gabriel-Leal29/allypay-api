package br.com.allypay.dto.divida;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;

import java.math.BigDecimal;

public record DividaResponse(
        UsuarioResumoResponse devedor,
        UsuarioResumoResponse credor,
        BigDecimal valor
) {
}