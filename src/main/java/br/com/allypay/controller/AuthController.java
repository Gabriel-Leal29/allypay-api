package br.com.allypay.controller;

import br.com.allypay.dto.login.EsqueciSenhaRequest;
import br.com.allypay.dto.login.LoginRequest;
import br.com.allypay.dto.login.LoginResponse;
import br.com.allypay.dto.login.RedefinirSenhaRequest;
import br.com.allypay.dto.login.RefreshRequest;
import br.com.allypay.dto.login.RegisterRequest;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.service.AuthService;
import br.com.allypay.service.RecuperacaoSenhaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Autenticação", description = "Cadastro e login de usuários. Endpoints públicos (não exigem token).")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final RecuperacaoSenhaService recuperacaoSenhaService;

    @Operation(
            summary = "Autentica um usuário",
            description = "Valida e-mail e senha e devolve o token de acesso (JWT, curta duração), "
                    + "um refresh token (longa duração, para renovar a sessão) e os dados do usuário."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login bem-sucedido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoginResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(
            summary = "Cadastra um novo usuário",
            description = "Cria uma conta com nome, e-mail e senha. O e-mail precisa ser único."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuário criado", content = @Content),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou e-mail já cadastrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @SecurityRequirements
    @PostMapping("/register")
    public ResponseEntity<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Operation(
            summary = "Renova a sessão",
            description = "Troca um refresh token válido por um novo token de acesso e um novo refresh token "
                    + "(o token usado é revogado — rotação). Use quando o token de acesso expirar (401)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessão renovada",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = LoginResponse.class))),
            @ApiResponse(responseCode = "401", description = "Refresh token inválido, expirado ou revogado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @SecurityRequirements
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @Operation(
            summary = "Encerra a sessão (logout)",
            description = "Revoga o refresh token informado. Idempotente: revogar uma sessão já encerrada também retorna 204."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Sessão encerrada", content = @Content)
    })
    @SecurityRequirements
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Solicita a recuperação de senha",
            description = "Envia um código de 6 dígitos ao e-mail informado, se houver conta com ele. "
                    + "Responde sempre 204 — não revela se o e-mail existe."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Se o e-mail existir, um código foi enviado", content = @Content),
            @ApiResponse(responseCode = "400", description = "E-mail inválido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @SecurityRequirements
    @PostMapping("/esqueci-senha")
    public ResponseEntity<Void> esqueciSenha(@Valid @RequestBody EsqueciSenhaRequest request) {
        recuperacaoSenhaService.solicitar(request.email());
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Redefine a senha com o código",
            description = "Valida o código recebido por e-mail e define a nova senha. "
                    + "Ao concluir, todas as sessões do usuário são revogadas."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Senha redefinida", content = @Content),
            @ApiResponse(responseCode = "400", description = "Código inválido/expirado ou dados inválidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @SecurityRequirements
    @PostMapping("/redefinir-senha")
    public ResponseEntity<Void> redefinirSenha(@Valid @RequestBody RedefinirSenhaRequest request) {
        recuperacaoSenhaService.redefinir(request.email(), request.codigo(), request.senhaNova());
        return ResponseEntity.noContent().build();
    }

}
