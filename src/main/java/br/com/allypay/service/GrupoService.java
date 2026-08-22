package br.com.allypay.service;

import br.com.allypay.dto.common.IdempotentResult;
import br.com.allypay.dto.common.PaginatedResponse;
import br.com.allypay.dto.despesa.ParticipanteResumoResponse;
import br.com.allypay.dto.despesa.ResumoGrupoResponse;
import br.com.allypay.dto.divida.DividaResponse;
import br.com.allypay.dto.grupo.CriacaoGrupoRequest;
import br.com.allypay.dto.grupo.GrupoResponse;
import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.exception.AcessoNegadoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.GrupoRepository;
import br.com.allypay.repository.PagamentoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class GrupoService {
    private final GrupoValidator grupoValidator;
    private final UsuarioValidator usuarioValidator;
    private final GrupoRepository grupoRepository;
    private final DespesaRepository despesaRepository;
    private final PagamentoRepository pagamentoRepository;
    private final SaldoCalculator saldoCalculator;

    public PaginatedResponse<GrupoResponse> listar(Long usuarioId, Pageable pageable) {
        return PaginatedResponse.from(
                grupoRepository.findByParticipantes_Id(usuarioId, pageable).map(this::toResponse)
        );
    }

    public GrupoResponse buscarPorId(Long grupoId, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);
        return toResponse(grupo);
    }

    public IdempotentResult<GrupoResponse> criar(
            CriacaoGrupoRequest request,
            Usuario usuario,
            String chaveIdempotencia
    ) {
        boolean comChave = chaveIdempotencia != null && !chaveIdempotencia.isBlank();
        if (comChave) {
            Optional<Grupo> existente = grupoRepository
                    .findByCriadoPorIdAndChaveIdempotencia(usuario.getId(), chaveIdempotencia);
            if (existente.isPresent()) {
                return IdempotentResult.existing(toResponse(existente.get()));
            }
        }

        Grupo grupo = Grupo.builder()
                .nomeGrupo(request.nomeGrupo())
                .criadoPor(usuario)
                .chaveIdempotencia(comChave ? chaveIdempotencia : null)
                .build();

        grupo.getParticipantes().add(usuario);

        try {
            return IdempotentResult.created(toResponse(grupoRepository.save(grupo)));
        } catch (DataIntegrityViolationException e) {
            if (comChave) {
                return grupoRepository
                        .findByCriadoPorIdAndChaveIdempotencia(usuario.getId(), chaveIdempotencia)
                        .map(g -> IdempotentResult.existing(toResponse(g)))
                        .orElseThrow(() -> e);
            }
            throw e;
        }
    }

    public GrupoResponse editar(Long grupoId, CriacaoGrupoRequest request, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);
        exigirDono(grupo, solicitante, "editar o grupo");

        grupo.setNomeGrupo(request.nomeGrupo());

        return toResponse(grupoRepository.save(grupo));
    }

    @Transactional
    public void excluir(Long grupoId, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);
        exigirDono(grupo, solicitante, "excluí-lo");

        pagamentoRepository.deleteByGrupo(grupo);
        despesaRepository.deleteByGrupo(grupo);
        grupoRepository.delete(grupo);
    }

    public GrupoResponse adicionarParticipante(Long grupoId, String email, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);
        exigirDono(grupo, solicitante, "adicionar participantes");

        Usuario novoParticipante = usuarioValidator.buscarPorEmail(email);

        grupoValidator.validarUsuarioNaoPertence(grupo, novoParticipante);

        grupo.getParticipantes().add(novoParticipante);
        return toResponse(grupoRepository.save(grupo));
    }

    @Transactional
    public GrupoResponse removerParticipante(Long grupoId, Long usuarioId, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);

        Usuario alvo = usuarioValidator.buscarPorId(usuarioId);

        boolean pertence = grupo.getParticipantes().stream()
                .anyMatch(u -> u.getId().equals(alvo.getId()));
        if (!pertence) {
            throw new RegraNegocioException("Usuário não faz parte deste grupo.");
        }

        boolean legado = grupo.getCriadoPor() == null;
        boolean removendoSiMesmo = alvo.getId().equals(solicitante.getId());
        boolean solicitanteEhDono = !legado
                && grupo.getCriadoPor().getId().equals(solicitante.getId());

        // O dono remove qualquer participante; um membro só pode remover a si mesmo (sair do grupo).
        if (!legado && !solicitanteEhDono && !removendoSiMesmo) {
            throw new AcessoNegadoException(
                    "Apenas o dono do grupo pode remover outros participantes.");
        }

        // O dono não pode sair do próprio grupo — deve excluí-lo.
        if (!legado && grupo.getCriadoPor().getId().equals(alvo.getId())) {
            throw new RegraNegocioException(
                    "O dono não pode sair do grupo. Exclua o grupo para encerrá-lo.");
        }

        if (despesaRepository.existsByGrupoAndPagoPor(grupo, alvo)) {
            throw new RegraNegocioException(
                    "Não é possível remover um participante que possui despesas no grupo.");
        }

        if (pagamentoRepository.existsByGrupoAndPagador(grupo, alvo)
                || pagamentoRepository.existsByGrupoAndRecebedor(grupo, alvo)) {
            throw new RegraNegocioException(
                    "Não é possível remover um participante que possui pagamentos no grupo.");
        }

        grupo.getParticipantes().removeIf(u -> u.getId().equals(alvo.getId()));
        return toResponse(grupoRepository.save(grupo));
    }

    public ResumoGrupoResponse obterResumo(Long grupoId, Usuario solicitante) {

        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);

        List<Despesa> despesas = despesaRepository.findByGrupo(grupo);
        List<Pagamento> pagamentos = pagamentoRepository.findByGrupo(grupo);

        BigDecimal totalDespesas = despesas.stream()
                .map(Despesa::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int quantidadeParticipantes = grupo.getParticipantes().size();
        BigDecimal valorPorPessoa = saldoCalculator.valorPorPessoa(despesas, quantidadeParticipantes);

        Map<Long, BigDecimal> saldos = saldoCalculator.calcularSaldos(
                grupo.getParticipantes(), despesas, pagamentos);

        List<ParticipanteResumoResponse> participantes = grupo.getParticipantes()
                .stream()
                .map(usuario -> {

                    BigDecimal totalPago = despesas.stream()
                            .filter(d -> d.getPagoPor().getId().equals(usuario.getId()))
                            .map(Despesa::getValor)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal saldo = saldos.getOrDefault(usuario.getId(), BigDecimal.ZERO);

                    return new ParticipanteResumoResponse(
                            new UsuarioResumoResponse(usuario.getId(), usuario.getNome()),
                            totalPago,
                            saldo
                    );
                })
                .toList();

        return new ResumoGrupoResponse(
                grupo.getId(),
                grupo.getNomeGrupo(),
                totalDespesas,
                valorPorPessoa,
                participantes
        );
    }

    public List<DividaResponse> calcularDividas(Long grupoId, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);

        List<Usuario> participantes = grupo.getParticipantes();
        if (participantes.isEmpty()) {
            return Collections.emptyList();
        }

        List<Despesa> despesas = despesaRepository.findByGrupo(grupo);
        List<Pagamento> pagamentos = pagamentoRepository.findByGrupo(grupo);

        Map<Long, BigDecimal> saldos = saldoCalculator.calcularSaldos(participantes, despesas, pagamentos);

        List<Map.Entry<Usuario, BigDecimal>> credores = new ArrayList<>();
        List<Map.Entry<Usuario, BigDecimal>> devedores = new ArrayList<>();
        for (Usuario usuario : participantes) {
            BigDecimal saldo = saldos.getOrDefault(usuario.getId(), BigDecimal.ZERO);
            if (saldo.compareTo(BigDecimal.ZERO) > 0) credores.add(Map.entry(usuario, saldo));
            if (saldo.compareTo(BigDecimal.ZERO) < 0) devedores.add(Map.entry(usuario, saldo));
        }

        credores.sort(Comparator.comparing(e -> e.getKey().getId()));
        devedores.sort(Comparator.comparing(e -> e.getKey().getId()));

        List<DividaResponse> resultado = new ArrayList<>();
        int i = 0, j = 0;
        while (i < devedores.size() && j < credores.size()) {
            Usuario devedor = devedores.get(i).getKey();
            Usuario credor = credores.get(j).getKey();
            BigDecimal divida = devedores.get(i).getValue().abs();
            BigDecimal credito = credores.get(j).getValue();
            BigDecimal valor = divida.min(credito);

            resultado.add(new DividaResponse(
                    new UsuarioResumoResponse(devedor.getId(), devedor.getNome()),
                    new UsuarioResumoResponse(credor.getId(), credor.getNome()),
                    valor
            ));

            devedores.set(i, Map.entry(devedor, devedores.get(i).getValue().add(valor)));
            credores.set(j, Map.entry(credor, credores.get(j).getValue().subtract(valor)));

            if (devedores.get(i).getValue().compareTo(BigDecimal.ZERO) == 0) i++;
            if (credores.get(j).getValue().compareTo(BigDecimal.ZERO) == 0) j++;
        }
        return resultado;
    }

    private void exigirDono(Grupo grupo, Usuario solicitante, String acao) {
        // Grupos legados (criados antes do campo "dono") não têm criadoPor: mantém aberto a qualquer participante.
        if (grupo.getCriadoPor() != null
                && !grupo.getCriadoPor().getId().equals(solicitante.getId())) {
            throw new AcessoNegadoException("Apenas o dono do grupo pode " + acao + ".");
        }
    }

    private GrupoResponse toResponse(Grupo grupo) {
        List<UsuarioResumoResponse> participantes = grupo.getParticipantes()
                .stream()
                .map(u -> new UsuarioResumoResponse(u.getId(), u.getNome()))
                .toList();

        UsuarioResumoResponse dono = grupo.getCriadoPor() == null
                ? null
                : new UsuarioResumoResponse(grupo.getCriadoPor().getId(), grupo.getCriadoPor().getNome());

        return new GrupoResponse(grupo.getId(), grupo.getNomeGrupo(), dono, participantes);
    }
}
