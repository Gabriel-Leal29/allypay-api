package br.com.allypay.controller;

import br.com.allypay.dto.lembrete.LembreteRequest;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.LembreteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Lembretes", description = "Lembrete amigável de dívida (push do credor para o devedor).")
@RestController
@RequestMapping("/grupos/{grupoId}/lembretes")
@RequiredArgsConstructor
public class LembreteController {

    private final LembreteService lembreteService;

    @Operation(
            summary = "Envia um lembrete de dívida",
            description = "O usuário autenticado (credor) envia um push amigável para um devedor do grupo, "
                    + "lembrando do valor em aberto. Não cria despesa nem acerto e não altera saldo. "
                    + "Limite de 1 lembrete por dia para o mesmo par de pessoas no grupo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Lembrete enviado (push disparado best-effort)", content = @Content),
            @ApiResponse(responseCode = "400", description = "Devedor fora do grupo, inativo, sem dívida, ou lembrete para si mesmo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou devedor não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "429", description = "Já enviou um lembrete para essa pessoa hoje (veja o header Retry-After)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<Void> enviar(
            @PathVariable Long grupoId,
            @Valid @RequestBody LembreteRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        lembreteService.enviar(grupoId, request, usuario);
        return ResponseEntity.noContent().build();
    }
}
