package br.com.allypay.dto.dashboard;

import br.com.allypay.dto.despesa.DespesaResponse;

import java.math.BigDecimal;
import java.util.List;

public record DashboardResponse(
        BigDecimal totalGasto,
        BigDecimal totalAReceber,
        BigDecimal totalAPagar,
        BigDecimal saldoGeral,
        int quantidadeGrupos,
        List<DespesaResponse> ultimasDespesas
) {
}
