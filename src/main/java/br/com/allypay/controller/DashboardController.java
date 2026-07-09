package br.com.allypay.controller;

import br.com.allypay.dto.dashboard.DashboardResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public ResponseEntity<DashboardResponse> obter(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(dashboardService.obter(usuario));
    }
}
