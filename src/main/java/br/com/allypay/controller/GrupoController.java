package br.com.allypay.controller;

import br.com.allypay.dto.despesa.ResumoGrupoResponse;
import br.com.allypay.dto.divida.DividaResponse;
import br.com.allypay.dto.grupo.AddParticipanteRequest;
import br.com.allypay.dto.grupo.CriacaoGrupoRequest;
import br.com.allypay.dto.grupo.GrupoResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.GrupoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/grupos")
@RequiredArgsConstructor
public class GrupoController {
    private final GrupoService grupoService;

    @GetMapping
    public ResponseEntity<List<GrupoResponse>> listarGrupos(@AuthenticationPrincipal Usuario usuario) {
        // pega o usuário através do token e puxa os grupos
        return ResponseEntity.ok(grupoService.listar(usuario.getId()));
    }

    @PostMapping
    public ResponseEntity<GrupoResponse> criarGrupo(
            @Valid @RequestBody CriacaoGrupoRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(grupoService.criar(request, usuario));
    }

    @PutMapping("/{grupoId}")
    public ResponseEntity<GrupoResponse> editarGrupo(
            @PathVariable Long grupoId,
            @Valid @RequestBody CriacaoGrupoRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.editar(grupoId, request, usuario));
    }

    @DeleteMapping("/{grupoId}")
    public ResponseEntity<Void> excluirGrupo(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        grupoService.excluir(grupoId, usuario);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{grupoId}/participantes")
    public ResponseEntity<GrupoResponse> adicionarParticipante(
            @PathVariable Long grupoId,
            @Valid @RequestBody AddParticipanteRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(
                grupoService.adicionarParticipante(grupoId, request.email(), usuario));
    }

    @DeleteMapping("/{grupoId}/participantes/{usuarioId}")
    public ResponseEntity<GrupoResponse> removerParticipante(
            @PathVariable Long grupoId,
            @PathVariable Long usuarioId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(
                grupoService.removerParticipante(grupoId, usuarioId, usuario));
    }

    @GetMapping("/{grupoId}/resumo")
    public ResponseEntity<ResumoGrupoResponse> resumo(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.obterResumo(grupoId, usuario));
    }

    @GetMapping("/{grupoId}/dividas")
    public ResponseEntity<List<DividaResponse>> listarDividas(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(grupoService.calcularDividas(grupoId, usuario));
    }
}
