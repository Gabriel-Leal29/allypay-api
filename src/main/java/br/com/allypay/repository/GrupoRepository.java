package br.com.allypay.repository;

import br.com.allypay.model.Grupo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GrupoRepository extends JpaRepository<Grupo, Long> {
    List<Grupo> findByParticipantes_Id(Long usuarioId);
}
