package br.com.allypay.dto.despesa;

import java.math.BigDecimal;
import java.util.List;

public record ResumoGrupoResponse(
        Long grupoId,
        String grupoNome,
        BigDecimal totalDespesas,
        BigDecimal valorPorPessoa,
        List<ParticipanteResumoResponse> participantes
) {
}
