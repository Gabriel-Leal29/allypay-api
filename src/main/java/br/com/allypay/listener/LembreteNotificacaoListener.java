package br.com.allypay.listener;

import br.com.allypay.event.LembreteEvent;
import br.com.allypay.service.NotificacaoService;
import br.com.allypay.util.FormatadorMoeda;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class LembreteNotificacaoListener {

    private final NotificacaoService notificacaoService;

    /**
     * Envia o push do lembrete após o commit do registro (AFTER_COMMIT + fallbackExecution, mesmo
     * molde dos outros listeners). O texto é escrito aqui (servidor), não pelo app — de propósito,
     * para não virar canal de recado livre.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void aoEnviarLembrete(LembreteEvent evento) {
        String titulo = "Lembrete de acerto";
        String corpo = evento.credorNome() + " lembrou que há " + FormatadorMoeda.reais(evento.valor())
                + " em aberto entre vocês no grupo " + evento.grupoNome() + ".";

        Map<String, String> dados = Map.of(
                "tipo", "lembrete",
                "grupoId", String.valueOf(evento.grupoId())
        );

        notificacaoService.enviarParaUsuarios(List.of(evento.devedor()), titulo, corpo, dados);
    }
}
