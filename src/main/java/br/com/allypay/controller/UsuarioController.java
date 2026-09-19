package br.com.allypay.controller;

import br.com.allypay.dto.usuario.AlterarSenhaRequest;
import br.com.allypay.dto.usuario.AtualizarPerfilRequest;
import br.com.allypay.dto.usuario.ExcluirContaRequest;
import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.ContaService;
import br.com.allypay.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Usuário", description = "Dados do usuário autenticado.")
@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final ContaService contaService;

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

    @Operation(
            summary = "Atualiza a foto de perfil",
            description = "Recebe uma imagem (JPEG ou PNG) via multipart no campo 'foto'. A imagem é "
                    + "redimensionada para 256x256 no servidor e armazenada no S3. Devolve o perfil com a nova fotoUrl."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Foto atualizada",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PerfilResponse.class))),
            @ApiResponse(responseCode = "400", description = "Arquivo ausente, formato inválido, muito grande ou armazenamento indisponível",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido", content = @Content)
    })
    @PostMapping(value = "/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PerfilResponse> atualizarFoto(
            @RequestParam("foto") MultipartFile foto,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(usuarioService.atualizarFoto(usuario, foto));
    }

    @Operation(
            summary = "Remove a foto de perfil",
            description = "Remove a foto do S3 e limpa a referência no usuário. Idempotente: remover quando não há foto também retorna 204."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Foto removida (ou já não existia)", content = @Content),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido", content = @Content)
    })
    @DeleteMapping("/foto")
    public ResponseEntity<Void> removerFoto(@AuthenticationPrincipal Usuario usuario) {
        usuarioService.removerFoto(usuario);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Exclui a conta do usuário autenticado",
            description = "Exige a senha atual. A conta é anonimizada (nome vira \"Usuário excluído\", "
                    + "e-mail/senha/foto são apagados) e desativada — o histórico financeiro dos demais "
                    + "membros é preservado. Todas as sessões e tokens de push são revogados; após o 204 "
                    + "o app deve limpar a sessão local e voltar ao login."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Conta excluída; sessões e tokens revogados", content = @Content),
            @ApiResponse(responseCode = "400", description = "Senha incorreta ou ausente",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente ou inválido", content = @Content)
    })
    @DeleteMapping
    public ResponseEntity<Void> excluirConta(
            @Valid @RequestBody ExcluirContaRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        contaService.excluir(usuario, request);
        return ResponseEntity.noContent().build();
    }
}
