package br.com.allypay.controller;

import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.model.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Usuário", description = "Dados do usuário autenticado.")
@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class UsuarioController {

    @Operation(
            summary = "Retorna o perfil do usuário autenticado",
            description = "Devolve id, nome e e-mail do usuário dono do token informado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil do usuário",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PerfilResponse.class))),
            @ApiResponse(responseCode = "403", description = "Token ausente ou inválido", content = @Content)
    })
    @GetMapping
    public ResponseEntity<PerfilResponse> perfil(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(new PerfilResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail()
        ));
    }
}
