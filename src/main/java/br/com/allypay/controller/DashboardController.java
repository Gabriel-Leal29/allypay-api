package br.com.allypay.controller;

import br.com.allypay.dto.dashboard.DashboardResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.DashboardService;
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

@Tag(name = "Dashboard", description = "Visão geral agregada de todos os grupos do usuário.")
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(
            summary = "Retorna o resumo geral do usuário",
            description = "Agrega todos os grupos do usuário: total gasto (o que ele pagou), total a receber, "
                    + "total a pagar, saldo geral, quantidade de grupos e as 5 despesas mais recentes."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumo agregado do usuário",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = DashboardResponse.class))),
            @ApiResponse(responseCode = "403", description = "Token ausente ou inválido", content = @Content)
    })
    @GetMapping
    public ResponseEntity<DashboardResponse> obter(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(dashboardService.obter(usuario));
    }
}
