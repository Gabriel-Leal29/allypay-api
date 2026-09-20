package br.com.allypay.repository;

import br.com.allypay.model.DispositivoToken;
import br.com.allypay.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DispositivoTokenRepository extends JpaRepository<DispositivoToken, Long> {

    // Etapa 3: registrar é um upsert — se o token já existe, atualiza o dono/atualizadoEm.
    Optional<DispositivoToken> findByToken(String token);

    // Etapa 5: pegar os tokens de todos os membros do grupo de uma vez para o envio.
    List<DispositivoToken> findByUsuarioIn(Collection<Usuario> usuarios);

    // Etapa 3 (logout).
    void deleteByToken(String token);

    // Etapa 4 (limpeza dos tokens que o FCM reportou como mortos) — apaga em lote, numa query só.
    @Modifying
    @Query("delete from DispositivoToken d where d.token in :tokens")
    void deleteByTokenIn(@Param("tokens") Collection<String> tokens);

    // Exclusão de conta: remove todos os aparelhos do usuário de uma vez.
    void deleteByUsuario(Usuario usuario);
}
