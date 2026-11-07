package br.com.allypay.dto.despesa;

import java.math.BigDecimal;
import java.util.List;

public record ResumoGrupoResponse(
        BigDecimal totalDespesas,
        BigDecimal valorPorPessoa,
        List<ParticipanteResumoResponse> participantes
) {
}
