package br.com.allypay.dto.grupo;

import jakarta.validation.constraints.NotBlank;

public record CriacaoGrupoRequest(
        @NotBlank(message = "O nome do grupo é obrigatório.")
        String nomeGrupo
) {

}
