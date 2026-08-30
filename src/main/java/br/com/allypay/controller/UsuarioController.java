package br.com.allypay.controller;

import br.com.allypay.dto.usuario.AlterarSenhaRequest;
import br.com.allypay.dto.usuario.AtualizarPerfilRequest;
import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.UsuarioService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Usuário", description = "Dados do usuário autenticado.")
@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    @Operation(
            summary = "Retorna o perfil do usuário autenticado",
            description = "Devolve id, nome e e-mail do usuário dono do token informado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil do usuário",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PerfilResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido", content = @Content)
    })
    @GetMapping
    public ResponseEntity<PerfilResponse> perfil(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(usuarioService.perfil(usuario));
    }

    @Operation(
            summary = "Atualiza o perfil do usuário autenticado",
            description = "Atualiza o nome do usuário dono do token. O e-mail é imutável: se enviado no corpo, é ignorado."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil atualizado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PerfilResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos (nome em branco ou fora do tamanho permitido)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido", content = @Content)
    })
    @PutMapping
    public ResponseEntity<PerfilResponse> atualizar(
            @Valid @RequestBody AtualizarPerfilRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(usuarioService.atualizarNome(usuario, request));
    }

    @Operation(
            summary = "Altera a senha do usuário autenticado",
            description = "Exige a senha atual. Ao trocar, todas as sessões (refresh tokens) do usuário são "
                    + "revogadas — o app deve mandar o usuário refazer o login."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Senha alterada; todas as sessões foram revogadas", content = @Content),
            @ApiResponse(responseCode = "400", description = "Senha atual incorreta ou nova senha inválida",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido", content = @Content)
    })
    @PutMapping("/senha")
    public ResponseEntity<Void> alterarSenha(
            @Valid @RequestBody AlterarSenhaRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        usuarioService.alterarSenha(usuario, request);
        return ResponseEntity.noContent().build();
    }
}
