package br.com.allypay.controller;

import br.com.allypay.dto.common.IdempotentResult;
import br.com.allypay.dto.common.PaginatedResponse;
import br.com.allypay.dto.despesa.CriacaoDespesaRequest;
import br.com.allypay.dto.despesa.DespesaResponse;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.DespesaService;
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

@Tag(name = "Despesas", description = "Registro e gestão de despesas dentro de um grupo.")
@RestController
@RequestMapping("/grupos/{grupoId}/despesas")
@RequiredArgsConstructor
public class DespesaController {

    private final DespesaService despesaService;

    @Operation(
            summary = "Lista as despesas do grupo (paginado)",
            description = "Retorna as despesas do grupo de forma paginada e ordenada (padrão: data desc). "
                    + "Aceita os parâmetros de query page, size e sort. Exige que o usuário participe do grupo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de despesas do grupo"),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<PaginatedResponse<DespesaResponse>> listar(
            @PathVariable Long grupoId,
            @ParameterObject @PageableDefault(size = 20, sort = {"data", "id"}, direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(despesaService.listar(grupoId, usuario, pageable));
    }

    @Operation(
            summary = "Cria uma despesa no grupo",
            description = "Registra uma despesa paga pelo usuário autenticado. A data é opcional (padrão: hoje) "
                    + "e a categoria é opcional."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Despesa criada",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = DespesaResponse.class))),
            @ApiResponse(responseCode = "200", description = "Reenvio idempotente: a despesa com essa Idempotency-Key já existia; devolve a original",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = DespesaResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<DespesaResponse> criar(
            @PathVariable Long grupoId,
            @Valid @RequestBody CriacaoDespesaRequest request,
            @Parameter(in = ParameterIn.HEADER, name = "Idempotency-Key",
                    description = "UUID v4 opcional. Reenvio com a mesma chave (pelo mesmo usuário) não cria de novo: devolve a despesa original com status 200.")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal Usuario usuario
    ) {
        IdempotentResult<DespesaResponse> resultado =
                despesaService.criar(grupoId, request, usuario, idempotencyKey);
        return ResponseEntity
                .status(resultado.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(resultado.body());
    }

    @Operation(
            summary = "Edita uma despesa",
            description = "Atualiza uma despesa do grupo. Apenas quem pagou a despesa pode alterá-la."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Despesa atualizada",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = DespesaResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo ou não pagou a despesa",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou despesa não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PutMapping("/{despesaId}")
    public ResponseEntity<DespesaResponse> editar(
            @PathVariable Long grupoId,
            @PathVariable Long despesaId,
            @Valid @RequestBody CriacaoDespesaRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(despesaService.editar(grupoId, despesaId, request, usuario));
    }

    @Operation(
            summary = "Exclui uma despesa",
            description = "Remove uma despesa do grupo. Apenas quem pagou a despesa pode excluí-la."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Despesa excluída", content = @Content),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo ou não pagou a despesa",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou despesa não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @DeleteMapping("/{despesaId}")
    public ResponseEntity<Void> excluir(
            @PathVariable Long grupoId,
            @PathVariable Long despesaId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        despesaService.excluir(grupoId, despesaId, usuario);
        return ResponseEntity.noContent().build();
    }
}
