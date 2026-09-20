package br.com.allypay.dto.usuario;

import jakarta.validation.constraints.NotBlank;

public record ExcluirContaRequest(
        @NotBlank(message = "A senha é obrigatória para excluir a conta.")
        String senha
) {
}
