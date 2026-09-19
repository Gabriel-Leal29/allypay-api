package br.com.allypay.repository;

import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GrupoRepository extends JpaRepository<Grupo, Long> {

    Optional<Grupo> findByCriadoPorIdAndChaveIdempotencia(Long criadoPorId, String chaveIdempotencia);

    List<Grupo> findByParticipantes_Id(Long usuarioId);

    List<Grupo> findByCriadoPor(Usuario criadoPor);

    Page<Grupo> findByParticipantes_Id(Long usuarioId, Pageable pageable);
}
