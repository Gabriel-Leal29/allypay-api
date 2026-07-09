package br.com.allypay.service;

import br.com.allypay.dto.despesa.ParticipanteResumoResponse;
import br.com.allypay.dto.despesa.ResumoGrupoResponse;
import br.com.allypay.dto.divida.DividaResponse;
import br.com.allypay.dto.grupo.CriacaoGrupoRequest;
import br.com.allypay.dto.grupo.GrupoResponse;
import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.GrupoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class GrupoService {
    private final GrupoValidator grupoValidator;
    private final UsuarioValidator usuarioValidator;
    private final GrupoRepository grupoRepository;
    private final DespesaRepository despesaRepository;

    public List<GrupoResponse> listar(Long usuarioId) {
        return grupoRepository.findByParticipantes_Id(usuarioId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public GrupoResponse criar(CriacaoGrupoRequest request, Usuario usuario) {
        Grupo grupo = Grupo.builder()
                .nomeGrupo(request.nomeGrupo())
                .build();

        grupo.getParticipantes().add(usuario);

        return toResponse(grupoRepository.save(grupo));
    }

    public GrupoResponse editar(Long grupoId, CriacaoGrupoRequest request, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);

        grupo.setNomeGrupo(request.nomeGrupo());

        return toResponse(grupoRepository.save(grupo));
    }

    @Transactional
    public void excluir(Long grupoId, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);

        despesaRepository.deleteByGrupo(grupo);
        grupoRepository.delete(grupo);
    }

    public GrupoResponse adicionarParticipante(Long grupoId, String email, Usuario solicitante) {
        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);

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

        if (despesaRepository.existsByGrupoAndPagoPor(grupo, alvo)) {
            throw new RegraNegocioException(
                    "Não é possível remover um participante que possui despesas no grupo.");
        }

        grupo.getParticipantes().removeIf(u -> u.getId().equals(alvo.getId()));
        return toResponse(grupoRepository.save(grupo));
    }

    public ResumoGrupoResponse obterResumo(Long grupoId, Usuario solicitante) {

        Grupo grupo = grupoValidator.validarParticipante(grupoId, solicitante);

        List<Despesa> despesas = despesaRepository.findByGrupo(grupo);

        BigDecimal totalDespesas = despesas.stream()
                .map(Despesa::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int quantidadeParticipantes = grupo.getParticipantes().size();

        BigDecimal valorPorPessoa = quantidadeParticipantes == 0
                ? BigDecimal.ZERO
                : totalDespesas.divide(
                BigDecimal.valueOf(quantidadeParticipantes),
                2,
                RoundingMode.HALF_UP
        );

        List<ParticipanteResumoResponse> participantes = grupo.getParticipantes()
                .stream()
                .map(usuario -> {

                    BigDecimal totalPago = despesas.stream()
                            .filter(d -> d.getPagoPor().getId().equals(usuario.getId()))
                            .map(Despesa::getValor)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal saldo = totalPago.subtract(valorPorPessoa);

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

        List<Despesa> despesas = despesaRepository.findByGrupo(grupo);
        int quantidadeParticipantes = grupo.getParticipantes().size();
        if (quantidadeParticipantes == 0) {
            return Collections.emptyList();
        }

        BigDecimal totalDespesas = despesas.stream()
                .map(Despesa::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal valorPorPessoa = totalDespesas.divide(
                BigDecimal.valueOf(quantidadeParticipantes), 2, RoundingMode.HALF_UP
        );

        Map<Usuario, BigDecimal> saldos = new HashMap<>();
        for (Usuario usuario : grupo.getParticipantes()) {
            BigDecimal totalPago = despesas.stream()
                    .filter(d -> d.getPagoPor().getId().equals(usuario.getId()))
                    .map(Despesa::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            saldos.put(usuario, totalPago.subtract(valorPorPessoa));
        }

        List<Map.Entry<Usuario, BigDecimal>> credores = new ArrayList<>();
        List<Map.Entry<Usuario, BigDecimal>> devedores = new ArrayList<>();
        for (Map.Entry<Usuario, BigDecimal> entry : saldos.entrySet()) {
            if (entry.getValue().compareTo(BigDecimal.ZERO) > 0) credores.add(entry);
            if (entry.getValue().compareTo(BigDecimal.ZERO) < 0) devedores.add(entry);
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

    private GrupoResponse toResponse(Grupo grupo) {
        List<UsuarioResumoResponse> participantes = grupo.getParticipantes()
                .stream()
                .map(u -> new UsuarioResumoResponse(u.getId(), u.getNome()))
                .toList();

        return new GrupoResponse(grupo.getId(), grupo.getNomeGrupo(), participantes);
    }
}
