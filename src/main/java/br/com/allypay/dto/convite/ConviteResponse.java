package br.com.allypay.dto.convite;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.model.StatusConvite;

import java.time.Instant;

public record ConviteResponse(
        Long id,
        Long grupoId,
        String grupoNome,
        UsuarioResumoResponse convidado,
        UsuarioResumoResponse convidadoPor,
        StatusConvite status,
        Instant criadoEm
) {
}
