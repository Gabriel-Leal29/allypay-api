package br.com.allypay.controller;

import br.com.allypay.dto.common.IdempotentResult;
import br.com.allypay.dto.common.PaginatedResponse;
import br.com.allypay.dto.despesa.ResumoGrupoResponse;
import br.com.allypay.dto.divida.DividaResponse;
import br.com.allypay.dto.grupo.AddParticipanteRequest;
import br.com.allypay.dto.grupo.CriacaoGrupoRequest;
import br.com.allypay.dto.grupo.GrupoResponse;
import br.com.allypay.exception.ApiErrorResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.GrupoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Grupos", description = "Criação e gestão de grupos, participantes, resumo financeiro e dívidas.")
@RestController
@RequestMapping("/grupos")
@RequiredArgsConstructor
public class GrupoController {
    private final GrupoService grupoService;

    @Operation(
            summary = "Lista os grupos do usuário (paginado)",
            description = "Retorna os grupos dos quais o usuário autenticado participa, de forma paginada e "
                    + "ordenada (padrão: nome). Aceita os parâmetros de query page, size e sort."
    )
    @GetMapping
    public ResponseEntity<PaginatedResponse<GrupoResponse>> listarGrupos(
            @ParameterObject @PageableDefault(size = 20, sort = {"nomeGrupo", "id"}) Pageable pageable,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.listar(usuario.getId(), pageable));
    }

    @Operation(
            summary = "Detalha um grupo",
            description = "Retorna um grupo específico (nome, dono e participantes). Exige que o usuário participe do grupo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Grupo encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = GrupoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @GetMapping("/{grupoId}")
    public ResponseEntity<GrupoResponse> buscar(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.buscarPorId(grupoId, usuario));
    }

    @Operation(
            summary = "Cria um grupo",
            description = "Cria um novo grupo e adiciona o usuário autenticado como primeiro participante."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Grupo criado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = GrupoResponse.class))),
            @ApiResponse(responseCode = "200", description = "Reenvio idempotente: o grupo com essa Idempotency-Key já existia; devolve o original",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = GrupoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<GrupoResponse> criarGrupo(
            @Valid @RequestBody CriacaoGrupoRequest request,
            @Parameter(in = ParameterIn.HEADER, name = "Idempotency-Key",
                    description = "UUID v4 opcional. Reenvio com a mesma chave (pelo mesmo usuário) não cria de novo: devolve o grupo original com status 200.")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal Usuario usuario
    ) {
        IdempotentResult<GrupoResponse> resultado =
                grupoService.criar(request, usuario, idempotencyKey);
        return ResponseEntity
                .status(resultado.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(resultado.body());
    }

    @Operation(
            summary = "Edita um grupo",
            description = "Atualiza o nome do grupo. Apenas o dono (criador) do grupo pode editar."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Grupo atualizado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = GrupoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PutMapping("/{grupoId}")
    public ResponseEntity<GrupoResponse> editarGrupo(
            @PathVariable Long grupoId,
            @Valid @RequestBody CriacaoGrupoRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.editar(grupoId, request, usuario));
    }

    @Operation(
            summary = "Exclui um grupo",
            description = "Remove o grupo e todas as suas despesas e quitações. Apenas o dono (criador) do grupo pode excluí-lo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Grupo excluído", content = @Content),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo ou não é o dono",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @DeleteMapping("/{grupoId}")
    public ResponseEntity<Void> excluirGrupo(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        grupoService.excluir(grupoId, usuario);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Adiciona um participante ao grupo",
            description = "Adiciona ao grupo o usuário identificado pelo e-mail informado. "
                    + "Apenas o dono (criador) do grupo pode adicionar participantes."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participante adicionado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = GrupoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou usuário já pertence ao grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Solicitante não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou usuário do e-mail não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @PostMapping("/{grupoId}/participantes")
    public ResponseEntity<GrupoResponse> adicionarParticipante(
            @PathVariable Long grupoId,
            @Valid @RequestBody AddParticipanteRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(
                grupoService.adicionarParticipante(grupoId, request.email(), usuario));
    }

    @Operation(
            summary = "Remove um participante do grupo",
            description = "O dono remove qualquer participante; um membro pode remover a si mesmo (sair do grupo). "
                    + "Não é permitido remover quem possui despesas/pagamentos no grupo, nem o próprio dono."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participante removido",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = GrupoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Usuário não pertence ao grupo ou possui despesas nele",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Solicitante não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo ou usuário não encontrados",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @DeleteMapping("/{grupoId}/participantes/{usuarioId}")
    public ResponseEntity<GrupoResponse> removerParticipante(
            @PathVariable Long grupoId,
            @PathVariable Long usuarioId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(
                grupoService.removerParticipante(grupoId, usuarioId, usuario));
    }

    @Operation(
            summary = "Resumo financeiro do grupo",
            description = "Retorna o total de despesas, o valor por pessoa e o saldo de cada participante do grupo."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumo do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResumoGrupoResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @GetMapping("/{grupoId}/resumo")
    public ResponseEntity<ResumoGrupoResponse> resumo(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.obterResumo(grupoId, usuario));
    }

    @Operation(
            summary = "Dívidas do grupo",
            description = "Calcula quem deve a quem no grupo, minimizando o número de transferências."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de dívidas (quem paga, quem recebe e quanto)",
                    content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = DividaResponse.class)))),
            @ApiResponse(responseCode = "403", description = "Usuário não participa do grupo",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Grupo não encontrado",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @GetMapping("/{grupoId}/dividas")
    public ResponseEntity<List<DividaResponse>> listarDividas(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.calcularDividas(grupoId, usuario));
    }
}
