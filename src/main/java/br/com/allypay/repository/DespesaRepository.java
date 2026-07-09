package br.com.allypay.repository;

import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface DespesaRepository extends JpaRepository<Despesa, Long> {
    List<Despesa> findByGrupo(Grupo grupo);

    List<Despesa> findByGrupoIn(Collection<Grupo> grupos);

    boolean existsByGrupoAndPagoPor(Grupo grupo, Usuario pagoPor);

    void deleteByGrupo(Grupo grupo);
}
