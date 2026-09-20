package br.com.allypay.dto.usuario;

public record UsuarioResumoResponse(
        Long id,
        String nome,
        String fotoUrl,

        boolean ativo
) {
}
