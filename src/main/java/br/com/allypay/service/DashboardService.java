package br.com.allypay.service;

import br.com.allypay.dto.dashboard.DashboardResponse;
import br.com.allypay.dto.despesa.DespesaResponse;
import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.GrupoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final int LIMITE_ULTIMAS_DESPESAS = 5;

    private final GrupoRepository grupoRepository;
    private final DespesaRepository despesaRepository;

    public DashboardResponse obter(Usuario usuario) {
        List<Grupo> grupos = grupoRepository.findByParticipantes_Id(usuario.getId());

        if (grupos.isEmpty()) {
            return new DashboardResponse(
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    0, List.of()
            );
        }

        List<Despesa> despesas = despesaRepository.findByGrupoIn(grupos);

        Map<Long, List<Despesa>> despesasPorGrupo = despesas.stream()
                .collect(Collectors.groupingBy(d -> d.getGrupo().getId()));

        // Quanto o usuário desembolsou (pagou) somando todos os grupos.
        BigDecimal totalGasto = somarPagasPor(despesas, usuario);

        BigDecimal totalAReceber = BigDecimal.ZERO;
        BigDecimal totalAPagar = BigDecimal.ZERO;

        for (Grupo grupo : grupos) {
            int quantidadeParticipantes = grupo.getParticipantes().size();
            if (quantidadeParticipantes == 0) {
                continue;
            }

            List<Despesa> despesasDoGrupo =
                    despesasPorGrupo.getOrDefault(grupo.getId(), List.of());

            BigDecimal totalDoGrupo = despesasDoGrupo.stream()
                    .map(Despesa::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal valorPorPessoa = totalDoGrupo.divide(
                    BigDecimal.valueOf(quantidadeParticipantes), 2, RoundingMode.HALF_UP
            );

            // Saldo do usuário no grupo: positivo = têm a receber; negativo = deve.
            BigDecimal saldoNoGrupo = somarPagasPor(despesasDoGrupo, usuario)
                    .subtract(valorPorPessoa);

            if (saldoNoGrupo.compareTo(BigDecimal.ZERO) > 0) {
                totalAReceber = totalAReceber.add(saldoNoGrupo);
            } else if (saldoNoGrupo.compareTo(BigDecimal.ZERO) < 0) {
                totalAPagar = totalAPagar.add(saldoNoGrupo.abs());
            }
        }

        BigDecimal saldoGeral = totalAReceber.subtract(totalAPagar);

        List<DespesaResponse> ultimasDespesas = despesas.stream()
                .sorted(Comparator
                        .comparing(Despesa::getData, Comparator.reverseOrder())
                        .thenComparing(Despesa::getId, Comparator.reverseOrder()))
                .limit(LIMITE_ULTIMAS_DESPESAS)
                .map(this::toDespesaResponse)
                .toList();

        return new DashboardResponse(
                totalGasto,
                totalAReceber,
                totalAPagar,
                saldoGeral,
                grupos.size(),
                ultimasDespesas
        );
    }

    private BigDecimal somarPagasPor(List<Despesa> despesas, Usuario usuario) {
        return despesas.stream()
                .filter(d -> d.getPagoPor().getId().equals(usuario.getId()))
                .map(Despesa::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private DespesaResponse toDespesaResponse(Despesa despesa) {
        return new DespesaResponse(
                despesa.getId(),
                despesa.getDescricao(),
                despesa.getValor(),
                despesa.getData(),
                despesa.getCategoria(),
                despesa.getGrupo().getId(),
                despesa.getGrupo().getNomeGrupo(),
                new UsuarioResumoResponse(
                        despesa.getPagoPor().getId(),
                        despesa.getPagoPor().getNome()
                )
        );
    }
}
