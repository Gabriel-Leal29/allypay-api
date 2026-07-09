package br.com.allypay.dto.despesa;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;

import java.math.BigDecimal;

public record ParticipanteResumoResponse(
        UsuarioResumoResponse usuario,
        BigDecimal pagou,
        BigDecimal saldo
) {
}