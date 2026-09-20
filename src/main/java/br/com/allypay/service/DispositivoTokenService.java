package br.com.allypay.service;

import br.com.allypay.dto.dispositivo.RegistrarDispositivoRequest;
import br.com.allypay.model.DispositivoToken;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DispositivoTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;

@Service
@RequiredArgsConstructor
public class DispositivoTokenService {

    private final DispositivoTokenRepository dispositivoTokenRepository;

    @Transactional
    public void registrar(Usuario usuario, RegistrarDispositivoRequest request) {
        Instant agora = Instant.now();

        DispositivoToken dispositivo = dispositivoTokenRepository.findByToken(request.token())
                .orElseGet(() -> DispositivoToken.builder()
                        .token(request.token())
                        .criadoEm(agora)
                        .build());

        dispositivo.setUsuario(usuario);
        dispositivo.setPlataforma(request.plataforma());
        dispositivo.setAtualizadoEm(agora);

        dispositivoTokenRepository.save(dispositivo);
    }
    
    @Transactional
    public void remover(Usuario usuario, String token) {
        dispositivoTokenRepository.findByToken(token)
                .filter(dispositivo -> dispositivo.getUsuario().getId().equals(usuario.getId()))
                .ifPresent(dispositivoTokenRepository::delete);
    }

    /** Exclusão de conta: apaga todos os aparelhos do usuário para não receber mais push. */
    @Transactional
    public void removerTodosDoUsuario(Usuario usuario) {
        dispositivoTokenRepository.deleteByUsuario(usuario);
    }

    /**
     * Remove em lote os tokens que o FCM reportou como mortos (não registrados/ inválidos).
     * Chamado pelo NotificacaoService após um envio, numa transação separada do I/O de rede.
     */
    @Transactional
    public void removerTokens(Collection<String> tokens) {
        if (tokens != null && !tokens.isEmpty()) {
            dispositivoTokenRepository.deleteByTokenIn(tokens);
        }
    }
}
