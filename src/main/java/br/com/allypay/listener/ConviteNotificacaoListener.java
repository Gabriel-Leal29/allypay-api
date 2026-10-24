package br.com.allypay.listener;

import br.com.allypay.event.ConviteEvent;
import br.com.allypay.service.NotificacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ConviteNotificacaoListener {

    private final NotificacaoService notificacaoService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void aoConvidar(ConviteEvent evento) {
        String titulo = "Convite para um grupo";
        String corpo = evento.convidadoPorNome() + " convidou você para o grupo "
                + evento.grupoNome() + ".";

        Map<String, String> dados = Map.of(
                "tipo", "convite",
                "grupoId", String.valueOf(evento.grupoId()),
                "conviteId", String.valueOf(evento.conviteId())
        );

        notificacaoService.enviarParaUsuarios(List.of(evento.convidado()), titulo, corpo, dados);
    }
}
