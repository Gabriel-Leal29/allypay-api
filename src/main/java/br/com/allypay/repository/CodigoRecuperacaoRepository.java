package br.com.allypay.repository;

import br.com.allypay.model.CodigoRecuperacao;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CodigoRecuperacaoRepository extends JpaRepository<CodigoRecuperacao, Long> {

    Optional<CodigoRecuperacao> findByUsuario(Usuario usuario);

    void deleteByUsuario(Usuario usuario);
}
