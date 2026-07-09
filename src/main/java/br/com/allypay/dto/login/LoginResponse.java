package br.com.allypay.dto.login;

import br.com.allypay.dto.usuario.PerfilResponse;

public record LoginResponse(String token, PerfilResponse usuario) {
}
