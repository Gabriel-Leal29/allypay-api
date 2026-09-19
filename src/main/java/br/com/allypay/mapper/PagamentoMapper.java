package br.com.allypay.mapper;

import br.com.allypay.dto.pagamento.PagamentoResponse;
import br.com.allypay.model.Pagamento;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Mapeia Pagamento → PagamentoResponse. */
@Component
@RequiredArgsConstructor
public class PagamentoMapper {

    private final UsuarioResumoMapper usuarioResumoMapper;

    public PagamentoResponse toResponse(Pagamento pagamento) {
        return new PagamentoResponse(
                pagamento.getId(),
                pagamento.getValor(),
                pagamento.getData(),
                pagamento.getGrupo().getId(),
                pagamento.getGrupo().getNomeGrupo(),
                usuarioResumoMapper.toResumo(pagamento.getPagador()),
                usuarioResumoMapper.toResumo(pagamento.getRecebedor()),
                pagamento.getStatus()
        );
    }
}
