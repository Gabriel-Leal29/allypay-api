package br.com.allypay.service;

import br.com.allypay.dto.common.PaginatedResponse;
import br.com.allypay.dto.pagamento.CriacaoPagamentoRequest;
import br.com.allypay.dto.pagamento.PagamentoResponse;
import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.exception.AcessoNegadoException;
import br.com.allypay.exception.RecursoNaoEncontradoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.PagamentoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class PagamentoService {

    private final PagamentoRepository pagamentoRepository;
    private final GrupoValidator grupoValidator;
    private final UsuarioValidator usuarioValidator;

    public PagamentoResponse registrar(
            Long grupoId,
            CriacaoPagamentoRequest request,
            Usuario pagador
    ) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, pagador);

        if (request.recebedorId().equals(pagador.getId())) {
            throw new RegraNegocioException("O pagador e o recebedor não podem ser a mesma pessoa.");
        }

        Usuario recebedor = usuarioValidator.buscarPorId(request.recebedorId());

        boolean recebedorNoGrupo = grupo.getParticipantes().stream()
                .anyMatch(u -> u.getId().equals(recebedor.getId()));
        if (!recebedorNoGrupo) {
            throw new RegraNegocioException("O recebedor não faz parte deste grupo.");
        }

        Pagamento pagamento = Pagamento.builder()
                .valor(request.valor())
                .data(request.data() != null ? request.data() : LocalDate.now())
                .grupo(grupo)
                .pagador(pagador)
                .recebedor(recebedor)
                .build();

        return toResponse(pagamentoRepository.save(pagamento));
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

        pagamentoRepository.delete(pagamento);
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
        return new PagamentoResponse(
                pagamento.getId(),
                pagamento.getValor(),
                pagamento.getData(),
                pagamento.getGrupo().getId(),
                pagamento.getGrupo().getNomeGrupo(),
                new UsuarioResumoResponse(
                        pagamento.getPagador().getId(),
                        pagamento.getPagador().getNome()
                ),
                new UsuarioResumoResponse(
                        pagamento.getRecebedor().getId(),
                        pagamento.getRecebedor().getNome()
                )
        );
    }
}
