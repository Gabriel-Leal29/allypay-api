package br.com.allypay.service;

import br.com.allypay.dto.common.IdempotentResult;
import br.com.allypay.dto.common.PaginatedResponse;
import br.com.allypay.dto.pagamento.CriacaoPagamentoRequest;
import br.com.allypay.dto.pagamento.PagamentoResponse;
import br.com.allypay.event.PagamentoNotificacaoEvent;
import br.com.allypay.mapper.PagamentoMapper;
import br.com.allypay.exception.AcessoNegadoException;
import br.com.allypay.exception.RecursoNaoEncontradoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.*;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.PagamentoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PagamentoService {

    private final PagamentoRepository pagamentoRepository;
    private final DespesaRepository despesaRepository;
    private final GrupoValidator grupoValidator;
    private final UsuarioValidator usuarioValidator;
    private final PagamentoMapper pagamentoMapper;
    private final SaldoCalculator saldoCalculator;
    private final ApplicationEventPublisher eventPublisher;

    public IdempotentResult<PagamentoResponse> registrar(
            Long grupoId,
            CriacaoPagamentoRequest request,
            Usuario pagador,
            String chaveIdempotencia
    ) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, pagador);

        boolean comChave = chaveIdempotencia != null && !chaveIdempotencia.isBlank();
        if (comChave) {
            Optional<Pagamento> existente = pagamentoRepository
                    .findByPagadorIdAndChaveIdempotencia(pagador.getId(), chaveIdempotencia);
            if (existente.isPresent()) {
                return IdempotentResult.existing(toResponse(existente.get()));
            }
        }

        if (request.recebedorId().equals(pagador.getId())) {
            throw new RegraNegocioException("O pagador e o destinatario não podem ser a mesma pessoa.");
        }

        Usuario recebedor = usuarioValidator.buscarPorId(request.recebedorId());

        boolean recebedorNoGrupo = grupo.getParticipantes().stream()
                .anyMatch(u -> u.getId().equals(recebedor.getId()));
        if (!recebedorNoGrupo) {
            throw new RegraNegocioException("O destinatario não faz parte deste grupo.");
        }

        boolean recebedorAtivo = recebedor.isAtivo();

        // Recebedor excluído não confirma nem contesta: a confirmação deixa de ser a defesa contra
        // acertos inventados. Então só deixamos quitar o que o pagador realmente deve a ele.
        if (!recebedorAtivo) {
            validarDividaComContaExcluida(grupo, pagador, recebedor, request.valor());
        }

        StatusPagamento status = recebedorAtivo
                ? StatusPagamento.AGUARDANDO_CONFIRMACAO
                : StatusPagamento.CONFIRMADO; //recebedor inativo, conta excluida

        Pagamento pagamento = Pagamento.builder()
                .valor(request.valor())
                .data(request.data() != null ? request.data() : LocalDate.now())
                .status(status)
                .grupo(grupo)
                .pagador(pagador)
                .recebedor(recebedor)
                .chaveIdempotencia(comChave ? chaveIdempotencia : null)
                .build();

        try {
            Pagamento salvo = pagamentoRepository.save(pagamento);
            if (recebedorAtivo) {
                publicarPagamento(grupo, salvo);
            }
            return IdempotentResult.created(toResponse(salvo));
        } catch (DataIntegrityViolationException e) {
            if (comChave) {
                return pagamentoRepository
                        .findByPagadorIdAndChaveIdempotencia(pagador.getId(), chaveIdempotencia)
                        .map(p -> IdempotentResult.existing(toResponse(p)))
                        .orElseThrow(() -> e);
            }
            throw e;
        }
    }
    private void validarDividaComContaExcluida(
            Grupo grupo, Usuario pagador, Usuario recebedor, BigDecimal valor) {
        BigDecimal maxima = saldoCalculator.dividaMaxima(
                grupo.getParticipantes(),
                despesaRepository.findByGrupo(grupo),
                pagamentoRepository.findByGrupo(grupo),
                pagador.getId(), recebedor.getId());

        if (maxima.signum() <= 0) {
            throw new RegraNegocioException("Você não tem dívidas com esta conta excluída.");
        }
        if (valor.compareTo(maxima.add(SaldoCalculator.TOLERANCIA_QUITACAO)) > 0) {
            throw new RegraNegocioException("O valor é maior do que você deve a esta conta excluída.");
        }
    }

    private void publicarPagamento(Grupo grupo, Pagamento pagamento) {
        Usuario destinatario = pagamento.getStatus() == StatusPagamento.AGUARDANDO_CONFIRMACAO
                ? pagamento.getRecebedor()   // criação:  avisa o recebedor
                : pagamento.getPagador();    // confirmado/rejeitado: avisa o pagador

        eventPublisher.publishEvent(new PagamentoNotificacaoEvent(
                grupo.getId(),
                grupo.getNomeGrupo(),
                pagamento.getId(),
                pagamento.getPagador().getNome(),
                pagamento.getRecebedor().getNome(),
                pagamento.getValor(),
                destinatario,
                pagamento.getStatus()
        ));
    }

    public PaginatedResponse<PagamentoResponse> listar(Long grupoId, Usuario usuario, Pageable pageable) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, usuario);

        return PaginatedResponse.from(
                pagamentoRepository.findByGrupo(grupo, pageable).map(this::toResponse)
        );
    }

    public void excluir(Long grupoId, Long pagamentoId, Usuario usuario) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, usuario);
        Pagamento pagamento = buscarPagamentoDoGrupo(pagamentoId, grupo);

        if (!pagamento.getPagador().getId().equals(usuario.getId())) {
            throw new AcessoNegadoException("Apenas quem registrou o pagamento pode estorná-lo.");
        }

        if (pagamento.getStatus() == StatusPagamento.CONFIRMADO
                && pagamento.getRecebedor().isAtivo()) {
            throw new RegraNegocioException("Não é possível estornar um pagamento já confirmado.");
        }

        pagamentoRepository.delete(pagamento);
    }

    public PagamentoResponse confirmarPagamento(Long grupoId, Long pagamentoId, Usuario usuario) {
        return alterarStatusPeloRecebedor(grupoId, pagamentoId, usuario, StatusPagamento.CONFIRMADO);
    }

    public PagamentoResponse rejeitarPagamento(Long grupoId, Long pagamentoId, Usuario usuario) {
        return alterarStatusPeloRecebedor(grupoId, pagamentoId, usuario, StatusPagamento.REJEITADO);
    }

    private PagamentoResponse alterarStatusPeloRecebedor(
            Long grupoId, Long pagamentoId, Usuario usuario, StatusPagamento alvo) {

        Grupo grupo = grupoValidator.validarParticipante(grupoId, usuario);
        Pagamento pagamento = buscarPagamentoDoGrupo(pagamentoId, grupo);

        if (!pagamento.getRecebedor().getId().equals(usuario.getId())) {
            throw new AcessoNegadoException(
                    "Apenas o destinatario pode confirmar ou rejeitar o pagamento.");
        }

        StatusPagamento atual = pagamento.getStatus();

        // Idempotente: já está no status desejado.
        if (atual == alvo) {
            return toResponse(pagamento);
        }

        // Só dá para transicionar a partir de PENDENTE.
        if (atual != StatusPagamento.AGUARDANDO_CONFIRMACAO) {
            String estado = atual == StatusPagamento.CONFIRMADO ? "confirmado" : "rejeitado";
            throw new RegraNegocioException(
                    "O pagamento já foi " + estado + " e não pode mais mudar de status.");
        }

        pagamento.setStatus(alvo);
        var response = toResponse(pagamentoRepository.save(pagamento));
        publicarPagamento(pagamento.getGrupo(), pagamento);
        return response;
    }

    private Pagamento buscarPagamentoDoGrupo(Long pagamentoId, Grupo grupo) {
        Pagamento pagamento = pagamentoRepository.findById(pagamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pagamento não encontrado."));

        if (!pagamento.getGrupo().getId().equals(grupo.getId())) {
            throw new RecursoNaoEncontradoException("Pagamento não encontrado neste grupo.");
        }

        return pagamento;
    }

    private PagamentoResponse toResponse(Pagamento pagamento) {
        return pagamentoMapper.toResponse(pagamento);
    }
}
