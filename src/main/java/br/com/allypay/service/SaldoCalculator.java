package br.com.allypay.service;

import br.com.allypay.model.Despesa;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.StatusPagamento;
import br.com.allypay.model.Usuario;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class SaldoCalculator {

    public static final BigDecimal TOLERANCIA_QUITACAO = new BigDecimal("0.01");

    public BigDecimal dividaMaxima(
            List<Usuario> participantes,
            List<Despesa> despesas,
            List<Pagamento> pagamentos,
            Long pagadorId,
            Long recebedorId
    ) {
        Map<Long, BigDecimal> saldos = calcularSaldos(participantes, despesas, pagamentos);
        BigDecimal dividaPagador = saldos.getOrDefault(pagadorId, BigDecimal.ZERO)
                .min(BigDecimal.ZERO).abs();               // parte negativa do saldo (o quanto ele deve)
        BigDecimal creditoRecebedor = saldos.getOrDefault(recebedorId, BigDecimal.ZERO)
                .max(BigDecimal.ZERO);                      // parte positiva do saldo (o quanto tem a receber)
        return dividaPagador.min(creditoRecebedor);
    }

    public Map<Long, BigDecimal> calcularSaldos(
            List<Usuario> participantes,
            List<Despesa> despesas,
            List<Pagamento> pagamentos
    ) {
        Map<Long, BigDecimal> saldos = new HashMap<>();
        if (participantes.isEmpty()) {
            return saldos;
        }

        // Só pagamentos confirmados pelo destinatario abatem a dívida; pendentes/rejeitados ficam de fora.
        List<Pagamento> confirmados = pagamentos.stream()
                .filter(p -> p.getStatus() == StatusPagamento.CONFIRMADO)
                .toList();

        for (Usuario participante : participantes) {
            Long id = participante.getId();

            BigDecimal pagouDespesas = despesas.stream()
                    .filter(d -> d.getPagoPor().getId().equals(id))
                    .map(Despesa::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Fatia da pessoa em cada despesa em que ela é participante (ver fatiaDe).
            BigDecimal minhaParteDespesas = despesas.stream()
                    .filter(d -> ehParticipante(d, id))
                    .map(d -> fatiaDe(d, id))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal quitacoesPagas = confirmados.stream()
                    .filter(p -> p.getPagador().getId().equals(id))
                    .map(Pagamento::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal quitacoesRecebidas = confirmados.stream()
                    .filter(p -> p.getRecebedor().getId().equals(id))
                    .map(Pagamento::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // despesasPagas - minhaParte + pagamentosFeitos - pagamentosRecebidos
            BigDecimal saldo = pagouDespesas
                    .subtract(minhaParteDespesas)
                    .add(quitacoesPagas)
                    .subtract(quitacoesRecebidas);

            saldos.put(id, saldo);
        }

        return saldos;
    }

    private boolean ehParticipante(Despesa despesa, Long usuarioId) {
        return despesa.getParticipantes().stream()
                .anyMatch(u -> u.getId().equals(usuarioId));
    }

    /**
     * Fatia de um participante da despesa. Os devedores pagam valor ÷ nº de participantes (HALF_UP);
     * quem pagou fica com o resto (valor − fatias dos outros) e absorve a diferença do arredondamento,
     * para mais ou para menos. Assim as fatias somam exatamente o valor da despesa e a soma dos saldos
     * do grupo dá zero — sem centavo de crédito que ninguém deve. O app (CalculadoraResumo) usa a mesma regra.
     */
    private BigDecimal fatiaDe(Despesa despesa, Long usuarioId) {
        BigDecimal fatia = fatiaPorParticipante(despesa);
        if (!despesa.getPagoPor().getId().equals(usuarioId)) {
            return fatia;
        }
        BigDecimal outros = BigDecimal.valueOf(despesa.getParticipantes().size() - 1L);
        return despesa.getValor().subtract(fatia.multiply(outros));
    }

    private BigDecimal fatiaPorParticipante(Despesa despesa) {
        int n = despesa.getParticipantes().size();
        if (n == 0) {
            return BigDecimal.ZERO; // defensivo: despesa sem participantes não é rateada
        }
        return despesa.getValor().divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
    }

    /**
     * Média informativa (total das despesas ÷ nº de participantes) usada só para exibição no resumo.
     * NÃO é a base do saldo — os saldos são rateados por despesa (ver calcularSaldos). Quando a
     * composição de participantes variou entre despesas, este agregado é apenas aproximado.
     */
    public BigDecimal valorPorPessoa(List<Despesa> despesas, int quantidadeParticipantes) {
        if (quantidadeParticipantes == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = despesas.stream()
                .map(Despesa::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(
                BigDecimal.valueOf(quantidadeParticipantes), 2, RoundingMode.HALF_UP);
    }
}
