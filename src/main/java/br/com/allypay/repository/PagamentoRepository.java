package br.com.allypay.repository;

import br.com.allypay.model.Grupo;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {
    List<Pagamento> findByGrupo(Grupo grupo);

    Page<Pagamento> findByGrupo(Grupo grupo, Pageable pageable);

    List<Pagamento> findByGrupoIn(Collection<Grupo> grupos);

    void deleteByGrupo(Grupo grupo);

    boolean existsByGrupoAndPagador(Grupo grupo, Usuario pagador);

    boolean existsByGrupoAndRecebedor(Grupo grupo, Usuario recebedor);
}
