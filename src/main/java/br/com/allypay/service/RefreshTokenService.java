package br.com.allypay.service;

import br.com.allypay.exception.CredenciaisInvalidasException;
import br.com.allypay.model.RefreshToken;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Gerencia os refresh tokens (sessões de longa duração).
 * <p>
 * O cliente recebe o token cru uma única vez; no banco fica apenas o SHA-256.
 * Cada uso rotaciona o token (o antigo é revogado e um novo é emitido).
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${jwt.refresh-expiration}")
    private long refreshExpirationMs;

    @Transactional
    public String gerar(Usuario usuario) {
        // higiene: descarta sessões já expiradas deste usuário
        refreshTokenRepository.deleteByUsuarioAndExpiraEmBefore(usuario, Instant.now());

        String tokenCru = gerarTokenOpaco();

        refreshTokenRepository.save(RefreshToken.builder()
                .tokenHash(hash(tokenCru))
                .usuario(usuario)
                .expiraEm(Instant.now().plusMillis(refreshExpirationMs))
                .build());

        return tokenCru;
    }

    @Transactional
    public RefreshToken validar(String tokenCru) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash(tokenCru))
                .orElseThrow(() ->
                        new CredenciaisInvalidasException("Sessão inválida. Faça login novamente."));

        if (token.getExpiraEm().isBefore(Instant.now())) {
            refreshTokenRepository.delete(token);
            throw new CredenciaisInvalidasException("Sessão expirada. Faça login novamente.");
        }

        return token;
    }

    @Transactional
    public void revogar(RefreshToken token) {
        refreshTokenRepository.delete(token);
    }

    @Transactional
    public void revogarSeExistir(String tokenCru) {
        refreshTokenRepository.findByTokenHash(hash(tokenCru))
                .ifPresent(refreshTokenRepository::delete);
    }

    /** Revoga todas as sessões do usuário — usado ao trocar a senha. */
    @Transactional
    public void revogarTodas(Usuario usuario) {
        refreshTokenRepository.deleteByUsuario(usuario);
    }

    private String gerarTokenOpaco() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível.", e);
        }
    }
}
