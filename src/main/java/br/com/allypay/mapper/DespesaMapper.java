package br.com.allypay.mapper;

import br.com.allypay.dto.despesa.DespesaResponse;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Mapeia Despesa → DespesaResponse. Usado por DespesaService e DashboardService (evita duplicar
 * o mesmo mapeamento nos dois).
 */
@Component
@RequiredArgsConstructor
public class DespesaMapper {

    private final UsuarioResumoMapper usuarioResumoMapper;

    public DespesaResponse toResponse(Despesa despesa) {
        return new DespesaResponse(
                despesa.getId(),
                despesa.getDescricao(),
                despesa.getValor(),
                despesa.getData(),
                despesa.getCategoria(),
                despesa.getGrupo().getId(),
                despesa.getGrupo().getNomeGrupo(),
                usuarioResumoMapper.toResumo(despesa.getPagoPor()),
                despesa.getParticipantes().stream().map(Usuario::getId).toList()
        );
    }
}
