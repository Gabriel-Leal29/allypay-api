package br.com.allypay.controller;

import br.com.allypay.dto.common.IdempotentResult;
import br.com.allypay.dto.common.PaginatedResponse;
import br.com.allypay.dto.pagamento.CriacaoPagamentoRequest;
import br.com.allypay.dto.pagamento.PagamentoResponse;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.PagamentoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Pagamentos", description = "Quitações (acertos) entre participantes de um grupo.")
@RestController
@RequestMapping("/grupos/{grupoId}/pagamentos")
@RequiredArgsConstructor
public class PagamentoController {

    private final PagamentoService pagamentoService;

    @Operation(
            summary = "Lista as quitações do grupo (paginado)",
            description = "Retorna os pagamentos registrados no grupo de forma paginada e ordenada (padrão: data desc). "
                    + "Aceita os parâmetros de query page, size e sort. Exige que o usuário participe do grupo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de quitações do grupo"),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<PaginatedResponse<PagamentoResponse>> listar(
            @PathVariable Long grupoId,
            @ParameterObject @PageableDefault(size = 20, sort = {"data", "id"}, direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(pagamentoService.listar(grupoId, usuario, pageable));
    }

    @Operation(
            summary = "Registra uma quitação",
            description = "Registra que o usuário autenticado (pagador) pagou um valor a outro participante "
                    + "(destinatario) para acertar dívidas. A data é opcional (padrão: hoje)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Quitação registrada",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PagamentoResponse.class))),
            @ApiResponse(responseCode = "200", description = "Reenvio idempotente: a quitação com essa Idempotency-Key já existia; devolve a original",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PagamentoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, destinatario igual ao pagador ou fora do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou destinatario não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<PagamentoResponse> registrar(
            @PathVariable Long grupoId,
            @Valid @RequestBody CriacaoPagamentoRequest request,
            @Parameter(in = ParameterIn.HEADER, name = "Idempotency-Key",
                    description = "UUID v4 opcional. Reenvio com a mesma chave (pelo mesmo pagador) não registra de novo: devolve a quitação original com status 200.")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal Usuario usuario
    ) {
        IdempotentResult<PagamentoResponse> resultado =
                pagamentoService.registrar(grupoId, request, usuario, idempotencyKey);
        return ResponseEntity
                .status(resultado.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(resultado.body());
    }

    @Operation(
            summary = "Estorna uma quitação",
            description = "Remove um pagamento registrado. Apenas quem registrou (o pagador) pode estorná-lo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Quitação estornada", content = @Content),
            @ApiResponse(responseCode = "400", description = "Pagamento já confirmado não pode ser estornado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo ou não registrou a quitação",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou quitação não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @DeleteMapping("/{pagamentoId}")
    public ResponseEntity<Void> excluir(
            @PathVariable Long grupoId,
            @PathVariable Long pagamentoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        pagamentoService.excluir(grupoId, pagamentoId, usuario);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Confirma o recebimento de uma quitação",
            description = "O destinatario confirma que recebeu o pagamento — só então ele passa a abater a dívida. "
                    + "Idempotente: confirmar algo já confirmado retorna 200."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pagamento confirmado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PagamentoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Pagamento já rejeitado (não pode ser confirmado)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não é o destinatario ou não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou quitação não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping("/{pagamentoId}/confirmar")
    public ResponseEntity<PagamentoResponse> confirmar(
            @PathVariable Long grupoId,
            @PathVariable Long pagamentoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(pagamentoService.confirmarPagamento(grupoId, pagamentoId, usuario));
    }

    @Operation(
            summary = "Rejeita uma quitação",
            description = "O destinatario nega que recebeu o pagamento. "
                    + "Idempotente: rejeitar algo já rejeitado retorna 200."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pagamento rejeitado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PagamentoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Pagamento já confirmado (não pode ser rejeitado)",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não é o destinatario ou não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou quitação não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping("/{pagamentoId}/rejeitar")
    public ResponseEntity<PagamentoResponse> rejeitar(
            @PathVariable Long grupoId,
            @PathVariable Long pagamentoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(pagamentoService.rejeitarPagamento(grupoId, pagamentoId, usuario));
    }
}
