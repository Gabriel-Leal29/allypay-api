package br.com.allypay.controller;

import br.com.allypay.dto.dispositivo.RegistrarDispositivoRequest;
import br.com.allypay.dto.dispositivo.RemoverDispositivoRequest;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.DispositivoTokenService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Dispositivos", description = "Tokens de push (FCM) dos aparelhos do usuário para notificações.")
@RestController
@RequestMapping("/me/dispositivos")
@RequiredArgsConstructor
public class DispositivoTokenController {

    private final DispositivoTokenService dispositivoTokenService;

    @Operation(
            summary = "Registra o token de push do aparelho",
            description = "Associa o token do FCM ao usuário autenticado. Upsert por token: reenviar o "
                    + "mesmo token (mesmo aparelho) apenas atualiza o registro, não duplica. O app deve "
                    + "chamar no login e sempre que o FCM emitir um novo token."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Token registrado/atualizado", content = @Content),
            @ApiResponse(responseCode = "400", description = "Token ausente ou inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token de autenticação ausente ou inválido", content = @Content)
    })
    @PostMapping
    public ResponseEntity<Void> registrar(
            @Valid @RequestBody RegistrarDispositivoRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        dispositivoTokenService.registrar(usuario, request);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Remove o token de push do aparelho",
            description = "Desassocia o token do FCM (chamar no logout, para o aparelho parar de receber "
                    + "notificações). Idempotente: remover um token inexistente também retorna 204."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Token removido (ou já não existia)", content = @Content),
            @ApiResponse(responseCode = "400", description = "Token ausente ou inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token de autenticação ausente ou inválido", content = @Content)
    })
    @DeleteMapping
    public ResponseEntity<Void> remover(
            @Valid @RequestBody RemoverDispositivoRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        dispositivoTokenService.remover(usuario, request.token());
        return ResponseEntity.noContent().build();
    }
}
