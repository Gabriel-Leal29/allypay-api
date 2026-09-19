package br.com.allypay.service;

import br.com.allypay.dto.common.IdempotentResult;
import br.com.allypay.dto.common.PaginatedResponse;
import br.com.allypay.dto.despesa.CriacaoDespesaRequest;
import br.com.allypay.dto.despesa.DespesaResponse;
import br.com.allypay.event.DespesaCriadaEvent;
import br.com.allypay.mapper.DespesaMapper;
import br.com.allypay.exception.AcessoNegadoException;
import br.com.allypay.exception.RecursoNaoEncontradoException;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.validation.GrupoValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DespesaService {

    private final DespesaRepository despesaRepository;
    private final GrupoValidator grupoValidator;
    private final DespesaMapper despesaMapper;
    private final ApplicationEventPublisher eventPublisher;

    public IdempotentResult<DespesaResponse> criar(
            Long grupoId,
            CriacaoDespesaRequest request,
            Usuario usuario,
            String chaveIdempotencia
    ) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, usuario);

        boolean comChave = chaveIdempotencia != null && !chaveIdempotencia.isBlank();
        if (comChave) {
            Optional<Despesa> existente = despesaRepository
                    .findByPagoPorIdAndChaveIdempotencia(usuario.getId(), chaveIdempotencia);
            if (existente.isPresent()) {
                return IdempotentResult.existing(toResponse(existente.get()));
            }
        }

        Despesa despesa = Despesa.builder()
                .descricao(request.descricao())
                .valor(request.valor())
                .data(request.data() != null ? request.data() : LocalDate.now())
                .categoria(request.categoria())
                .grupo(grupo)
                .pagoPor(usuario)
                .participantes(participantesAtivos(grupo))
                .chaveIdempotencia(comChave ? chaveIdempotencia : null)
                .build();

        try {
            Despesa salva = despesaRepository.save(despesa);
            publicarDespesaCriada(grupo, usuario, salva);
            return IdempotentResult.created(toResponse(salva));
        } catch (DataIntegrityViolationException e) {
            if (comChave) {
                return despesaRepository
                        .findByPagoPorIdAndChaveIdempotencia(usuario.getId(), chaveIdempotencia)
                        .map(d -> IdempotentResult.existing(toResponse(d)))
                        .orElseThrow(() -> e);
            }
            throw e;
        }
    }

    /**
     * Snapshot de quem divide a despesa: membros do grupo no momento da criação, exceto contas
     * excluídas (anonimizadas). Um usuário excluído continua no grupo para resolver o histórico
     * antigo, mas não deve entrar em despesas novas — senão viraria uma fatia fantasma que ninguém paga.
     */
    private List<Usuario> participantesAtivos(Grupo grupo) {
        return grupo.getParticipantes().stream()
                .filter(Usuario::isAtivo)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** Notifica os demais participantes (todos menos o autor) sobre a nova despesa. */
    private void publicarDespesaCriada(Grupo grupo, Usuario autor, Despesa despesa) {
        List<Usuario> destinatarios = grupo.getParticipantes().stream()
                .filter(participante -> !participante.getId().equals(autor.getId()))
                .toList();

        if (destinatarios.isEmpty()) {
            return;
        }

        // escreve o evento e o spring procura
        // um @EventListener/@TransactionalEventListener
        // q receba um DespesaCriadaEvent como parametro
        // no caso o DespesaNotificacaoListener
        eventPublisher.publishEvent(new DespesaCriadaEvent(
                grupo.getId(),
                grupo.getNomeGrupo(),
                autor.getNome(),
                despesa.getDescricao(),
                despesa.getValor(),
                destinatarios
        ));
    }

    public PaginatedResponse<DespesaResponse> listar(Long grupoId, Usuario usuario, Pageable pageable) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, usuario);

        return PaginatedResponse.from(
                despesaRepository.findByGrupo(grupo, pageable).map(this::toResponse)
        );
    }

    public DespesaResponse editar(
            Long grupoId,
            Long despesaId,
            CriacaoDespesaRequest request,
            Usuario usuario
    ) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, usuario);
        Despesa despesa = buscarDespesaDoGrupo(despesaId, grupo);
        validarAutor(despesa, usuario);

        despesa.setDescricao(request.descricao());
        despesa.setValor(request.valor());
        despesa.setCategoria(request.categoria());
        if (request.data() != null) {
            despesa.setData(request.data());
        }

        return toResponse(despesaRepository.save(despesa));
    }

    public void excluir(Long grupoId, Long despesaId, Usuario usuario) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, usuario);
        Despesa despesa = buscarDespesaDoGrupo(despesaId, grupo);
        validarAutor(despesa, usuario);

        despesaRepository.delete(despesa);
    }

    private Despesa buscarDespesaDoGrupo(Long despesaId, Grupo grupo) {
        Despesa despesa = despesaRepository.findById(despesaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Despesa não encontrada."));

        if (!despesa.getGrupo().getId().equals(grupo.getId())) {
            throw new RecursoNaoEncontradoException("Despesa não encontrada neste grupo.");
        }

        return despesa;
    }

    private void validarAutor(Despesa despesa, Usuario usuario) {
        if (!despesa.getPagoPor().getId().equals(usuario.getId())) {
            throw new AcessoNegadoException("Apenas quem pagou a despesa pode alterá-la.");
        }
    }

    private DespesaResponse toResponse(Despesa despesa) {
        return despesaMapper.toResponse(despesa);
    }
}
