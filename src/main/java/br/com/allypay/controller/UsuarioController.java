package br.com.allypay.controller;

import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.model.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class UsuarioController {

    @GetMapping
    public ResponseEntity<PerfilResponse> perfil(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(new PerfilResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail()
        ));
    }
}
