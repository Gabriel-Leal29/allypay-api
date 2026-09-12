package br.com.allypay.dto.despesa;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.model.Categoria;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DespesaResponse(
        Long id,
        String descricao,
        BigDecimal valor,
        LocalDate data,
        Categoria categoria,
        Long grupoId,
        String grupoNome,
        UsuarioResumoResponse pagoPor,
        List<Long> participantesIds
) {
}
