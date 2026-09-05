package br.com.allypay.repository;

import br.com.allypay.model.CodigoRecuperacao;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CodigoRecuperacaoRepository extends JpaRepository<CodigoRecuperacao, Long> {

    Optional<CodigoRecuperacao> findByUsuario(Usuario usuario);

    void deleteByUsuario(Usuario usuario);

    @Modifying
    @Query("update CodigoRecuperacao c set c.tentativas = c.tentativas + 1 where c.id = :id")
    void incrementarTentativas(@Param("id") Long id);
}
