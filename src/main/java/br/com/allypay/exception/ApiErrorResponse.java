package br.com.allypay.exception;

import java.time.LocalDateTime;

public record ApiErrorResponse(

        LocalDateTime timestamp,
        Integer status,
        String error,
        String message,
        String path

) {
}