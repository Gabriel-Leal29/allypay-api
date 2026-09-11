package br.com.allypay.service;

import br.com.allypay.config.FirebaseConfig;
import br.com.allypay.model.DispositivoToken;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DispositivoTokenRepository;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Motor de envio de notificações push (FCM). É best-effort: se o Firebase não estiver configurado,
 * não houver destinatários, ou o envio falhar, nada quebra a operação de negócio que chamou.
 * Após enviar, remove do banco os tokens que o FCM reportou como mortos (aparelho desinstalou o app,
 * token expirou etc.), para a base não acumular lixo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificacaoService {

    private final FirebaseConfig firebaseConfig;
    private final DispositivoTokenRepository dispositivoTokenRepository;
    private final DispositivoTokenService dispositivoTokenService;

    /**
     * Envia uma notificação para todos os aparelhos dos usuários informados.
     *
     * @param destinatarios usuários que devem receber (cada um pode ter vários aparelhos)
     * @param titulo        título da notificação
     * @param corpo         texto da notificação
     * @param dados         payload opcional (chave/valor) para o app usar (ex.: navegar até o grupo)
     */
    public void enviarParaUsuarios(
            Collection<Usuario> destinatarios,
            String titulo,
            String corpo,
            Map<String, String> dados
    ) {
        if (!firebaseConfig.estaConfigurado()) {
            log.debug("Firebase desativado; notificacao '{}' ignorada.", titulo);
            return;
        }
        if (destinatarios == null || destinatarios.isEmpty()) {
            return;
        }

        List<String> tokens = dispositivoTokenRepository.findByUsuarioIn(destinatarios).stream()
                .map(DispositivoToken::getToken)
                .toList();
        if (tokens.isEmpty()) {
            return;
        }

        MulticastMessage.Builder builder = MulticastMessage.builder()
                .setNotification(Notification.builder().setTitle(titulo).setBody(corpo).build())
                .addAllTokens(tokens);
        if (dados != null && !dados.isEmpty()) {
            builder.putAllData(dados);
        }

        BatchResponse resposta;
        try {
            resposta = FirebaseMessaging.getInstance().sendEachForMulticast(builder.build());
        } catch (FirebaseMessagingException e) {
            log.warn("Falha ao enviar notificacoes push (titulo={}).", titulo, e);
            return;
        }

        limparTokensMortos(resposta, tokens);
    }

    /** Detecta os tokens que o FCM rejeitou por serem inválidos/não registrados e os remove. */
    private void limparTokensMortos(BatchResponse resposta, List<String> tokens) {
        if (resposta.getFailureCount() == 0) {
            return;
        }

        List<String> mortos = identificarTokensMortos(resposta, tokens);
        if (!mortos.isEmpty()) {
            dispositivoTokenService.removerTokens(mortos);
            log.info("Removidos {} token(s) de push invalidos apos envio.", mortos.size());
        }
    }

    /** Percorre a resposta do FCM e devolve os tokens mortos permanentes (não registrados/ inválidos). */
    private List<String> identificarTokensMortos(BatchResponse resposta, List<String> tokens) {
        List<SendResponse> respostas = resposta.getResponses();
        List<String> mortos = new ArrayList<>();
        for (int i = 0; i < respostas.size(); i++) {
            SendResponse item = respostas.get(i);
            if (item.isSuccessful() || item.getException() == null) {
                continue;
            }
            MessagingErrorCode codigo = item.getException().getMessagingErrorCode();
            if (codigo == MessagingErrorCode.UNREGISTERED || codigo == MessagingErrorCode.INVALID_ARGUMENT) {
                mortos.add(tokens.get(i));
            }
        }
        return mortos;
    }
}
