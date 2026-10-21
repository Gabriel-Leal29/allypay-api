package br.com.allypay.exception;

import lombok.Getter;

/**
 * Limite de requisições atingido (HTTP 429). Carrega o Retry-After em segundos, que o handler
 * expõe no header de mesmo nome.
 */
@Getter
public class LimiteExcedidoException extends RuntimeException {

    private final long retryAfterSegundos;

    public LimiteExcedidoException(String mensagem, long retryAfterSegundos) {
        super(mensagem);
        this.retryAfterSegundos = retryAfterSegundos;
    }

}
