package br.com.allypay.repository;

import br.com.allypay.model.Convite;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.StatusConvite;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConviteRepository extends JpaRepository<Convite, Long> {

    List<Convite> findByConvidadoAndStatus(Usuario convidado, StatusConvite status);

    boolean existsByGrupoAndConvidadoAndStatus(Grupo grupo, Usuario convidado, StatusConvite status);

    void deleteByGrupo(Grupo grupo);
}
