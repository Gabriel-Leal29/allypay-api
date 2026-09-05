package br.com.allypay.service;

import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.CodigoRecuperacao;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.CodigoRecuperacaoRepository;
import br.com.allypay.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RecuperacaoSenhaService {

    private static final int VALIDADE_MINUTOS = 8;
    private static final Duration VALIDADE = Duration.ofMinutes(VALIDADE_MINUTOS);
    private static final int MAX_TENTATIVAS = 5;

    private final CodigoRecuperacaoRepository codigoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final TentativaRecuperacaoService tentativaService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public void solicitar(String email) {
        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(email);

        if (usuarioOpt.isEmpty()) {
            // n  achar o usuário so retorna, nao mostra q n existe no sistema
            return;
        }
        Usuario usuario = usuarioOpt.get();

        // Mantém no máximo um código ativo por usuário.
        codigoRepository.deleteByUsuario(usuario);

        String codigo = gerarCodigo();
        codigoRepository.save(CodigoRecuperacao.builder()
                .usuario(usuario)
                .codigoHash(hash(codigo))
                .expiraEm(Instant.now().plus(VALIDADE))
                .tentativas(0)
                .build());

        emailService.enviarCodigoRecuperacao(usuario.getEmail(), codigo, VALIDADE_MINUTOS);
    }

    // Valida o código e redefine a senha. Falhas retornam mensagem genérica.
    // No sucesso, revoga todas as sessões
    @Transactional
    public void redefinir(String email, String codigoInformado, String senhaNova) {
        // se n achar o usuário, n falo q ele n existe no sistema
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new RegraNegocioException("Código inválido ou expirado."));

        CodigoRecuperacao codigo = codigoRepository.findByUsuario(usuario)
                .orElseThrow(() -> new RegraNegocioException("Código inválido ou expirado."));

        if (codigo.getExpiraEm().isBefore(Instant.now())) {
            throw new RegraNegocioException("Código inválido ou expirado.");
        }

        if (codigo.getTentativas() >= MAX_TENTATIVAS) {
            throw new RegraNegocioException("Muitas tentativas. Solicite um novo código.");
        }

        if (!codigo.getCodigoHash().equals(hash(codigoInformado))) {
            // Conta a tentativa numa transação separada, para persistir mesmo com o rollback do throw.
            tentativaService.registrarFalha(codigo.getId());
            throw new RegraNegocioException("Código inválido ou expirado.");
        }

        usuario.setSenha(passwordEncoder.encode(senhaNova));
        usuarioRepository.save(usuario);
        codigoRepository.delete(codigo);
        refreshTokenService.revogarTodas(usuario);
    }

    private String gerarCodigo() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private String hash(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível.", e);
        }
    }
}
