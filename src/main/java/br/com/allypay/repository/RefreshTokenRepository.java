package br.com.allypay.repository;

import br.com.allypay.model.RefreshToken;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    void deleteByUsuarioAndExpiraEmBefore(Usuario usuario, Instant limite);

    void deleteByUsuario(Usuario usuario);
}
