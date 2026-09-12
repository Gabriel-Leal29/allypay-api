package br.com.allypay.dto.pagamento;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CriacaoPagamentoRequest(
        @NotNull(message = "O destinatario é obrigatório.")
        Long recebedorId,

        @NotNull(message = "O valor é obrigatório.")
        @Positive(message = "O valor deve ser maior que zero.")
        BigDecimal valor,

        @PastOrPresent(message = "A data não pode ser no futuro.")
        LocalDate data
) {
}
