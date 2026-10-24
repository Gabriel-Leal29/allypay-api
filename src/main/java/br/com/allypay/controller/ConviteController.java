package br.com.allypay.controller;

import br.com.allypay.dto.convite.ConviteResponse;
import br.com.allypay.dto.grupo.AddParticipanteRequest;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.ConviteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Convites", description = "Convite para entrar em grupo (exige aceite do convidado).")
@RestController
@RequiredArgsConstructor
public class ConviteController {

    private final ConviteService conviteService;

    @Operation(
            summary = "Convida um usuário para o grupo",
            description = "O dono do grupo convida (por e-mail) um usuário. O convidado NÃO entra no grupo "
                    + "agora: recebe uma notificação e precisa aceitar. Substitui o antigo \"adicionar participante\"."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Convite criado (notificação enviada)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ConviteResponse.class))),
            @ApiResponse(responseCode = "400", description = "E-mail inválido, usuário já é membro, ou já há um convite pendente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Solicitante não participa do grupo ou não é o dono",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou usuário do e-mail não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping("/grupos/{grupoId}/convites")
    public ResponseEntity<ConviteResponse> convidar(
            @PathVariable Long grupoId,
            @Valid @RequestBody AddParticipanteRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(conviteService.convidar(grupoId, request.email(), usuario));
    }

    @Operation(
            summary = "Lista os convites pendentes do usuário",
            description = "Convites que o usuário autenticado recebeu e ainda não respondeu."
    )
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Convites pendentes",
            content = @Content(mediaType = "application/json",
                    array = @ArraySchema(schema = @Schema(implementation = ConviteResponse.class)))))
    @GetMapping("/me/convites")
    public ResponseEntity<List<ConviteResponse>> meusConvites(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(conviteService.listarMeus(usuario));
    }

    @Operation(
            summary = "Aceita um convite",
            description = "O convidado aceita e passa a fazer parte do grupo. Só o próprio convidado pode aceitar."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Convite aceito; o usuário entrou no grupo", content = @Content),
            @ApiResponse(responseCode = "400", description = "Convite já respondido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "O convite não é do usuário autenticado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Convite não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping("/me/convites/{conviteId}/aceitar")
    public ResponseEntity<Void> aceitar(
            @PathVariable Long conviteId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        conviteService.aceitar(conviteId, usuario);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Recusa um convite",
            description = "O convidado recusa o convite; ninguém entra no grupo. Só o próprio convidado pode recusar."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Convite recusado", content = @Content),
            @ApiResponse(responseCode = "400", description = "Convite já respondido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "O convite não é do usuário autenticado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Convite não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping("/me/convites/{conviteId}/recusar")
    public ResponseEntity<Void> recusar(
            @PathVariable Long conviteId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        conviteService.recusar(conviteId, usuario);
        return ResponseEntity.noContent().build();
    }
}
