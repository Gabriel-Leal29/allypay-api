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

            BigDecimal quitacoesPagas = confirmados.stream()
                    .filter(p -> p.getPagador().getId().equals(id))
                    .map(Pagamento::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal quitacoesRecebidas = confirmados.stream()
                    .filter(p -> p.getRecebedor().getId().equals(id))
                    .map(Pagamento::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // despesasPagas - valorPorPessoa + pagamentosFeitos - pagamentosRecebidos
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
