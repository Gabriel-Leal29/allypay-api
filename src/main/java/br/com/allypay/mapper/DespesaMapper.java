package br.com.allypay.mapper;

import br.com.allypay.dto.dashboard.DespesaDoDashboardResponse;
import br.com.allypay.dto.despesa.DespesaResponse;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Mapeia Despesa para DTOs de resposta. Dois mapeamentos: {@link #toResponse} para o recurso
 * aninhado ({@code /grupos/{id}/despesas}), onde o grupo já está na URL; e
 * {@link #toResponseComGrupo} para o dashboard, que mistura grupos e precisa do grupo em cada item.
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
                usuarioResumoMapper.toResumo(despesa.getPagoPor()),
                participantesIds(despesa)
        );
    }

    public DespesaDoDashboardResponse toResponseComGrupo(Despesa despesa) {
        return new DespesaDoDashboardResponse(
                despesa.getId(),
                despesa.getDescricao(),
                despesa.getValor(),
                despesa.getData(),
                despesa.getCategoria(),
                despesa.getGrupo().getId(),
                despesa.getGrupo().getNomeGrupo(),
                usuarioResumoMapper.toResumo(despesa.getPagoPor()),
                participantesIds(despesa)
        );
    }

    private List<Long> participantesIds(Despesa despesa) {
        return despesa.getParticipantes().stream().map(Usuario::getId).toList();
    }
}
