package br.com.allypay.dto.lembrete;

import jakarta.validation.constraints.NotNull;

public record LembreteRequest(
        @NotNull(message = "O devedor é obrigatório.")
        Long devedorId
) {
}
