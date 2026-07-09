package br.com.allypay.service;

import br.com.allypay.model.Despesa;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.Usuario;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fonte única do cálculo de saldo de um grupo.
 * <p>
 * Saldo líquido de um participante = (o que pagou em despesas − a parte dele)
 * + quitações que ele pagou − quitações que ele recebeu.
 * Positivo = tem a receber; negativo = deve.
 */
@Component
public class SaldoCalculator {

    public Map<Long, BigDecimal> calcularSaldos(
            List<Usuario> participantes,
            List<Despesa> despesas,
            List<Pagamento> pagamentos
    ) {
        Map<Long, BigDecimal> saldos = new HashMap<>();
        int quantidade = participantes.size();
        if (quantidade == 0) {
            return saldos;
        }

        BigDecimal valorPorPessoa = valorPorPessoa(despesas, quantidade);

        for (Usuario participante : participantes) {
            Long id = participante.getId();

            BigDecimal pagouDespesas = despesas.stream()
                    .filter(d -> d.getPagoPor().getId().equals(id))
                    .map(Despesa::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal quitacoesPagas = pagamentos.stream()
                    .filter(p -> p.getPagador().getId().equals(id))
                    .map(Pagamento::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal quitacoesRecebidas = pagamentos.stream()
                    .filter(p -> p.getRecebedor().getId().equals(id))
                    .map(Pagamento::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal saldo = pagouDespesas
                    .subtract(valorPorPessoa)
                    .add(quitacoesPagas)
                    .subtract(quitacoesRecebidas);

            saldos.put(id, saldo);
        }

        return saldos;
    }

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
