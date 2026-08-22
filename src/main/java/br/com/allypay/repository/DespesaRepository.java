package br.com.allypay.repository;

import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DespesaRepository extends JpaRepository<Despesa, Long> {

    Optional<Despesa> findByPagoPorIdAndChaveIdempotencia(Long pagoPorId, String chaveIdempotencia);

    List<Despesa> findByGrupo(Grupo grupo);

    Page<Despesa> findByGrupo(Grupo grupo, Pageable pageable);

    List<Despesa> findByGrupoIn(Collection<Grupo> grupos);

    boolean existsByGrupoAndPagoPor(Grupo grupo, Usuario pagoPor);

    void deleteByGrupo(Grupo grupo);
}
