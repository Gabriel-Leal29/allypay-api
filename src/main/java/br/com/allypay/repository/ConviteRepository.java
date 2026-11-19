package br.com.allypay.repository;

import br.com.allypay.model.Convite;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.StatusConvite;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConviteRepository extends JpaRepository<Convite, Long> {

    // Convites que o usuário recebeu e ainda não respondeu.
    List<Convite> findByConvidadoAndStatus(Usuario convidado, StatusConvite status);

    // Evita convite duplicado: já existe um pendente para esse usuário neste grupo?
    boolean existsByGrupoAndConvidadoAndStatus(Grupo grupo, Usuario convidado, StatusConvite status);

    void deleteByGrupo(Grupo grupo);
}
