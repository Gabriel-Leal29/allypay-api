package br.com.allypay.repository;

import br.com.allypay.model.DispositivoToken;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DispositivoTokenRepository extends JpaRepository<DispositivoToken, Long> {

    Optional<DispositivoToken> findByToken(String token);

    List<DispositivoToken> findByUsuarioIn(Collection<Usuario> usuarios);

    void deleteByToken(String token);

    @Modifying
    @Query("delete from DispositivoToken d where d.token in :tokens")
    void deleteByTokenIn(@Param("tokens") Collection<String> tokens);

    void deleteByUsuario(Usuario usuario);
}
