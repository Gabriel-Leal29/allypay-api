package br.com.allypay.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class FormatadorMoeda {

    private FormatadorMoeda() {
    }
    public static String reais(BigDecimal valor) {
        return "R$ " + valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
}
