package br.com.allypay.controller;

import br.com.allypay.dto.despesa.CriacaoDespesaRequest;
import br.com.allypay.dto.despesa.DespesaResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.DespesaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/grupos/{grupoId}/despesas")
@RequiredArgsConstructor
public class DespesaController {

    private final DespesaService despesaService;

    @GetMapping
    public ResponseEntity<List<DespesaResponse>> listar(
            @PathVariable Long grupoId,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(despesaService.listar(grupoId, usuario));
    }

    @PostMapping
    public ResponseEntity<DespesaResponse> criar(
            @PathVariable Long grupoId,
            @Valid @RequestBody CriacaoDespesaRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(despesaService.criar(grupoId, request, usuario));
    }

    @PutMapping("/{despesaId}")
    public ResponseEntity<DespesaResponse> editar(
            @PathVariable Long grupoId,
            @PathVariable Long despesaId,
            @Valid @RequestBody CriacaoDespesaRequest request,
            @AuthenticationPrincipal Usuario usuario
    ) {
        return ResponseEntity.ok(despesaService.editar(grupoId, despesaId, request, usuario));
    }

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
