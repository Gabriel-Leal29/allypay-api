package br.com.allypay.dto.grupo;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;

import java.util.List;

public record GrupoResponse(
        Long id,
        String nomeGrupo,
        UsuarioResumoResponse dono,
        List<UsuarioResumoResponse> participantes
) {
}
