package br.com.allypay.service;

import br.com.allypay.dto.convite.ConviteResponse;
import br.com.allypay.event.ConviteEvent;
import br.com.allypay.exception.AcessoNegadoException;
import br.com.allypay.exception.RecursoNaoEncontradoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.mapper.UsuarioResumoMapper;
import br.com.allypay.model.Convite;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.StatusConvite;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.ConviteRepository;
import br.com.allypay.repository.GrupoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ConviteService {

    private final GrupoValidator grupoValidator;
    private final UsuarioValidator usuarioValidator;
    private final GrupoRepository grupoRepository;
    private final ConviteRepository conviteRepository;
    private final UsuarioResumoMapper usuarioResumoMapper;
    private final ApplicationEventPublisher eventPublisher;

    public ConviteResponse convidar(Long grupoId, String email, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante); // 403 se não participa
        exigirDono(grupo, solicitante);                                         // 403 se não é o dono

        Usuario convidado = usuarioValidator.buscarPorEmail(email);             // 404 se não existe
        grupoValidator.validarUsuarioNaoPertence(grupo, convidado);            // 400 se já é membro (inclui o dono)

        if (conviteRepository.existsByGrupoAndConvidadoAndStatus(grupo, convidado, StatusConvite.PENDENTE)) {
            throw new RegraNegocioException("Já existe um convite pendente para este usuário.");
        }

        Convite convite = conviteRepository.save(Convite.builder()
                .grupo(grupo)
                .convidado(convidado)
                .convidadoPor(solicitante)
                .status(StatusConvite.PENDENTE)
                .criadoEm(Instant.now())
                .build());

        eventPublisher.publishEvent(new ConviteEvent(
                grupo.getId(), grupo.getNomeGrupo(), convite.getId(), solicitante.getNome(), convidado));

        return toResponse(convite);
    }

    /** Convites que o usuário autenticado recebeu e ainda não respondeu. */
    public List<ConviteResponse> listarMeus(Usuario usuario) {
        return conviteRepository.findByConvidadoAndStatus(usuario, StatusConvite.PENDENTE)
                .stream().map(this::toResponse).toList();
    }

    /** O convidado aceita: agora sim entra no grupo. */
    @Transactional
    public void aceitar(Long conviteId, Usuario usuario) {
        Convite convite = buscarConvitePendenteDoUsuario(conviteId, usuario);
        Grupo grupo = convite.getGrupo();

        boolean jaMembro = grupo.getParticipantes().stream()
                .anyMatch(u -> u.getId().equals(usuario.getId()));
        if (!jaMembro) {
            grupo.getParticipantes().add(usuario);
            grupoRepository.save(grupo);
        }

        convite.setStatus(StatusConvite.ACEITO);
        convite.setRespondidoEm(Instant.now());
        conviteRepository.save(convite);
    }

    /** O convidado recusa: o convite é encerrado, ninguém entra no grupo. */
    @Transactional
    public void recusar(Long conviteId, Usuario usuario) {
        Convite convite = buscarConvitePendenteDoUsuario(conviteId, usuario);
        convite.setStatus(StatusConvite.RECUSADO);
        convite.setRespondidoEm(Instant.now());
        conviteRepository.save(convite);
    }

    private Convite buscarConvitePendenteDoUsuario(Long conviteId, Usuario usuario) {
        Convite convite = conviteRepository.findById(conviteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Convite não encontrado."));

        if (!convite.getConvidado().getId().equals(usuario.getId())) {
            throw new AcessoNegadoException("Este convite não é seu.");
        }
        if (convite.getStatus() != StatusConvite.PENDENTE) {
            throw new RegraNegocioException("Este convite já foi respondido.");
        }
        return convite;
    }

    // Grupos legados (criadoPor null) mantêm o fallback: qualquer participante pode convidar.
    private void exigirDono(Grupo grupo, Usuario solicitante) {
        if (grupo.getCriadoPor() != null
                && !grupo.getCriadoPor().getId().equals(solicitante.getId())) {
            throw new AcessoNegadoException("Apenas o dono do grupo pode convidar participantes.");
        }
    }

    private ConviteResponse toResponse(Convite c) {
        return new ConviteResponse(
                c.getId(),
                c.getGrupo().getId(),
                c.getGrupo().getNomeGrupo(),
                usuarioResumoMapper.toResumo(c.getConvidado()),
                usuarioResumoMapper.toResumo(c.getConvidadoPor()),
                c.getStatus(),
                c.getCriadoEm());
    }
}
