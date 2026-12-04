package br.com.allypay.exception;

import lombok.Getter;

@Getter
public class LimiteExcedidoException extends RuntimeException {

    private final long retryAfterSegundos;

    public LimiteExcedidoException(String mensagem, long retryAfterSegundos) {
        super(mensagem);
        this.retryAfterSegundos = retryAfterSegundos;
    }

}
