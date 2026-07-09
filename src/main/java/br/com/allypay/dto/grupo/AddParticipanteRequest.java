package br.com.allypay.dto.grupo;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AddParticipanteRequest(
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "E-mail inválido.")
        String email
) {

}
