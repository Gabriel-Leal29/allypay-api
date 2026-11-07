package br.com.allypay.dto.pagamento;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.model.StatusPagamento;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PagamentoResponse(
        Long id,
        BigDecimal valor,
        LocalDate data,
        UsuarioResumoResponse pagador,
        UsuarioResumoResponse recebedor,
        StatusPagamento status
) {
}
