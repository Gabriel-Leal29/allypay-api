package br.com.allypay.util;

import java.math.BigDecimal;

public final class FormatadorMoeda {

    private FormatadorMoeda() {
    }
    public static String reais(BigDecimal valor) {
        return "R$ " + valor.toPlainString().replace('.', ',');
    }
}
