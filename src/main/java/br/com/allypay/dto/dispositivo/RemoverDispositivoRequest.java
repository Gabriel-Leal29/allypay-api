package br.com.allypay.dto.dispositivo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RemoverDispositivoRequest(
        @NotBlank(message = "O token do dispositivo é obrigatório.")
        @Size(max = 512, message = "Token do dispositivo muito longo.")
        String token
) {
}
