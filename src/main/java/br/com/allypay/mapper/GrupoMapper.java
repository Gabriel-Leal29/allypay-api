package br.com.allypay.mapper;

import br.com.allypay.dto.grupo.GrupoResponse;
import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.model.Grupo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** Mapeia Grupo → GrupoResponse (dono + participantes já com foto resolvida). */
@Component
@RequiredArgsConstructor
public class GrupoMapper {

    private final UsuarioResumoMapper usuarioResumoMapper;

    public GrupoResponse toResponse(Grupo grupo) {
        List<UsuarioResumoResponse> participantes = grupo.getParticipantes()
                .stream()
                .map(usuarioResumoMapper::toResumo)
                .toList();

        UsuarioResumoResponse dono = usuarioResumoMapper.toResumo(grupo.getCriadoPor());

        return new GrupoResponse(grupo.getId(), grupo.getNomeGrupo(), dono, participantes);
    }
}
