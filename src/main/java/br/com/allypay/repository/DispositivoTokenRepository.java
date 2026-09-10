package br.com.allypay.repository;

import br.com.allypay.model.DispositivoToken;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DispositivoTokenRepository extends JpaRepository<DispositivoToken, Long> {

    // Etapa 3: registrar é um upsert — se o token já existe, atualiza o dono/atualizadoEm.
    Optional<DispositivoToken> findByToken(String token);

    // Etapa 5: pegar os tokens de todos os membros do grupo de uma vez para o envio.
    List<DispositivoToken> findByUsuarioIn(Collection<Usuario> usuarios);

    // Etapa 3 (logout) e etapa 5 (limpeza de token morto reportado pelo FCM).
    void deleteByToken(String token);
}
