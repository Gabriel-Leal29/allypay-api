package br.com.allypay.repository;

import br.com.allypay.model.Grupo;
import br.com.allypay.model.Lembrete;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface LembreteRepository extends JpaRepository<Lembrete, Long> {

    // Limite diário: já existe lembrete deste trio (grupo, credor, devedor) a partir de `limite`?
    boolean existsByGrupoAndCredorAndDevedorAndEnviadoEmAfter(
            Grupo grupo, Usuario credor, Usuario devedor, Instant limite);

    void deleteByGrupo(Grupo grupo);
}
