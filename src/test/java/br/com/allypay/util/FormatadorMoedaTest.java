package br.com.allypay.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormatadorMoedaTest {

    @Test
    void sempreMostraDuasCasasDecimais() {
        assertEquals("R$ 250,00", FormatadorMoeda.reais(new BigDecimal("250")));
        assertEquals("R$ 250,00", FormatadorMoeda.reais(new BigDecimal("250.0")));
        assertEquals("R$ 33,33", FormatadorMoeda.reais(new BigDecimal("33.33")));
    }
}
