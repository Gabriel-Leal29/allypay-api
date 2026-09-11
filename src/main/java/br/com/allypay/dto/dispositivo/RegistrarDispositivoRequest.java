package br.com.allypay.dto.dispositivo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistrarDispositivoRequest(
        @NotBlank(message = "O token do dispositivo é obrigatório.")
        @Size(max = 512, message = "Token do dispositivo muito longo.")
        String token,

        @Size(max = 20, message = "Plataforma inválida.")
        String plataforma
) {
}
