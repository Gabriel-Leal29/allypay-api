package br.com.allypay.service;

import br.com.allypay.dto.lembrete.LembreteRequest;
import br.com.allypay.event.LembreteEvent;
import br.com.allypay.exception.LimiteExcedidoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Lembrete;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.LembreteRepository;
import br.com.allypay.repository.PagamentoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LembreteService {

    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    private final GrupoValidator grupoValidator;
    private final UsuarioValidator usuarioValidator;
    private final DespesaRepository despesaRepository;
    private final PagamentoRepository pagamentoRepository;
    private final LembreteRepository lembreteRepository;
    private final SaldoCalculator saldoCalculator;
    private final ApplicationEventPublisher eventPublisher;

    public void enviar(Long grupoId, LembreteRequest request, Usuario credor) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, credor);

        Usuario devedor = usuarioValidator.buscarPorId(request.devedorId());
        boolean devedorNoGrupo = grupo.getParticipantes().stream()
                .anyMatch(u -> u.getId().equals(devedor.getId()));
        if (!devedorNoGrupo) {
            throw new RegraNegocioException("O usuário não faz parte deste grupo.");
        }

        if (devedor.getId().equals(credor.getId())) {
            throw new RegraNegocioException("Você não pode enviar um lembrete para si mesmo.");
        }

        // Conta excluída não tem para onde receber push.
        if (!devedor.isAtivo()) {
            throw new RegraNegocioException("Não é possível enviar lembrete para uma conta excluída.");
        }

        // O devedor realmente deve ao credor neste grupo (mesma conta do "quem paga quem").
        BigDecimal valor = dividaDoDevedor(grupo, devedor, credor);
        if (valor.signum() <= 0) {
            throw new RegraNegocioException("Este usuário não tem dívidas com você neste grupo.");
        }

        Instant inicioDoDia = LocalDate.now(ZONA).atStartOfDay(ZONA).toInstant();
        if (lembreteRepository.existsByGrupoAndCredorAndDevedorAndEnviadoEmAfter(
                grupo, credor, devedor, inicioDoDia)) {
            throw new LimiteExcedidoException(
                    "Você já lembrou " + devedor.getNome() + " hoje. Tente de novo amanhã.",
                    segundosAteProximaMeiaNoite());
        }

        lembreteRepository.save(Lembrete.builder()
                .grupo(grupo)
                .credor(credor)
                .devedor(devedor)
                .enviadoEm(Instant.now())
                .build());

        eventPublisher.publishEvent(new LembreteEvent(
                grupo.getId(), grupo.getNomeGrupo(), credor.getNome(), valor, devedor));
    }

    /** Quanto o devedor deve ao credor neste grupo: min entre a dívida dele e o crédito do credor. */
    private BigDecimal dividaDoDevedor(Grupo grupo, Usuario devedor, Usuario credor) {
        List<Despesa> despesas = despesaRepository.findByGrupo(grupo);
        List<Pagamento> pagamentos = pagamentoRepository.findByGrupo(grupo);
        return saldoCalculator.dividaMaxima(
                grupo.getParticipantes(), despesas, pagamentos, devedor.getId(), credor.getId());
    }

    private long segundosAteProximaMeiaNoite() {
        Instant proxima = LocalDate.now(ZONA).plusDays(1).atStartOfDay(ZONA).toInstant();
        return Math.max(1, Duration.between(Instant.now(), proxima).getSeconds());
    }
}
