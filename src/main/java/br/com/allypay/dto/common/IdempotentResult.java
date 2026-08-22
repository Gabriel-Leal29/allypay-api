package br.com.allypay.dto.common;

public record IdempotentResult<T>(T body, boolean created) {

    public static <T> IdempotentResult<T> created(T body) {
        return new IdempotentResult<>(body, true);
    }

    public static <T> IdempotentResult<T> existing(T body) {
        return new IdempotentResult<>(body, false);
    }
}
