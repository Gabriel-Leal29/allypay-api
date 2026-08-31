package br.com.allypay.dto.usuario;

public record PerfilResponse(
        Long id,
        String nome,
        String email,
        String fotoUrl
) {
}
