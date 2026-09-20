package br.com.allypay.service;

import br.com.allypay.dto.usuario.ExcluirContaRequest;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.StatusPagamento;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.CodigoRecuperacaoRepository;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.GrupoRepository;
import br.com.allypay.repository.PagamentoRepository;
import br.com.allypay.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Exclusão de conta (LGPD + requisito da Play Store).
 * <p>
 * Não apaga a linha do usuário: anonimiza os dados pessoais e desativa o acesso
 * ({@code ativo = false}). O registro precisa continuar existindo porque as despesas
 * guardam um snapshot de quem participou e o rateio dos <b>outros</b> membros depende
 * dele — apagar reescreveria retroativamente a conta de todo mundo. Nas listas o usuário
 * aparece como "Usuário excluído".
 */
@Service
@RequiredArgsConstructor
public class ContaService {

    private static final Logger log = LoggerFactory.getLogger(ContaService.class);
    private static final String NOME_ANONIMO = "Usuário excluído";

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final DispositivoTokenService dispositivoTokenService;
    private final CodigoRecuperacaoRepository codigoRecuperacaoRepository;
    private final GrupoRepository grupoRepository;
    private final DespesaRepository despesaRepository;
    private final PagamentoRepository pagamentoRepository;
    private final SaldoCalculator saldoCalculator;
    private final S3Service s3Service;

    //Transfere os grupos que o usuário é dono para o membro ativo mais antigo (menor id).
    private void transferirGruposDoDono(Usuario dono) {
        for (Grupo grupo : grupoRepository.findByCriadoPor(dono)) {
            Optional<Usuario> novoDono = grupo.getParticipantes().stream()
                    .filter(u -> !u.getId().equals(dono.getId()))
                    .filter(Usuario::isAtivo)
                    .min(Comparator.comparing(Usuario::getId)); //menor ID

            if (novoDono.isPresent()) {
                grupo.setCriadoPor(novoDono.get());
                grupoRepository.save(grupo);
            } else {
                // Ninguém ativo para assumir: encerra o grupo e seu histórico.
                pagamentoRepository.deleteByGrupo(grupo);
                despesaRepository.deleteByGrupo(grupo);
                grupoRepository.delete(grupo);
            }
        }
    }

    /**
     * Resolve os acertos AGUARDANDO_CONFIRMACAO em que o excluído é o RECEBEDOR. Cada um é confirmado
     * só até a dívida real do pagador (mesma checagem do registrar) — o que passar disso seria um acerto
     * inventado e é descartado. Silencioso (não passa pelo fluxo de notificação). Acertos em que o excluído
     * é o PAGADOR não são tocados: o recebedor continua ativo e decide normalmente.
     */
    private void resolverAcertosPendentesRecebidos(Usuario recebedor) {
        List<Pagamento> pendentes = pagamentoRepository
                .findByRecebedorAndStatus(recebedor, StatusPagamento.AGUARDANDO_CONFIRMACAO);

        for (Pagamento pagamento : pendentes) {
            Grupo grupo = pagamento.getGrupo();
            BigDecimal maxima = saldoCalculator.dividaMaxima(
                    grupo.getParticipantes(),
                    despesaRepository.findByGrupo(grupo),
                    pagamentoRepository.findByGrupo(grupo),
                    pagamento.getPagador().getId(), recebedor.getId());

            if (pagamento.getValor().compareTo(maxima.add(SaldoCalculator.TOLERANCIA_QUITACAO)) <= 0) {
                pagamento.setStatus(StatusPagamento.CONFIRMADO);
                pagamentoRepository.saveAndFlush(pagamento); // reflete no cálculo do próximo pendente
            } else {
                pagamentoRepository.delete(pagamento);        // acerto sem dívida correspondente: descarta
                pagamentoRepository.flush();
            }
        }
    }

    @Transactional
    public void excluir(Usuario usuario, ExcluirContaRequest request) {
        if (!passwordEncoder.matches(request.senha(), usuario.getSenha())) {
            throw new RegraNegocioException("Senha incorreta.");
        }

        transferirGruposDoDono(usuario);
        resolverAcertosPendentesRecebidos(usuario);

        // Guarda a chave da foto para remover do S3
        String fotoChave = usuario.getFotoChave();

        // Anonimiza os dados pessoais. O e-mail vira uma sentinela única (constraint unique +
        // é a chave de login); a senha vira um hash aleatório que ninguém conhece a origem.
        usuario.setNome(NOME_ANONIMO);
        usuario.setEmail("excluido+" + usuario.getId() + "@allypay.local");
        usuario.setSenha(passwordEncoder.encode(UUID.randomUUID().toString()));
        usuario.setFotoChave(null);
        usuario.setAtivo(false);
        usuarioRepository.save(usuario);

        // Encerra tudo que dá acesso ou permite contato.
        refreshTokenService.revogarTodas(usuario);
        dispositivoTokenService.removerTodosDoUsuario(usuario);
        codigoRecuperacaoRepository.deleteByUsuario(usuario);

        // Remove a foto do S3
        if (fotoChave != null && s3Service.estaConfigurado()) {
            try {
                s3Service.remover(fotoChave);
            } catch (RuntimeException e) {
                log.warn("Falha ao remover foto do S3 na exclusão da conta (chave={}): {}",
                        fotoChave, e.getMessage());
            }
        }
    }
}
