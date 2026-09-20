package br.com.allypay.service;

import br.com.allypay.model.Despesa;
import br.com.allypay.model.Pagamento;
import br.com.allypay.model.StatusPagamento;
import br.com.allypay.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Testa o rateio por despesa do SaldoCalculator. Estes casos são o "contrato" que o cálculo offline
 * do app (CalculadoraResumo) precisa reproduzir byte a byte — em especial o arredondamento por despesa.
 */
@DisplayName("SaldoCalculator - rateio por participantes de cada despesa")
class SaldoCalculatorTest {

    private final SaldoCalculator calculator = new SaldoCalculator();

    private final Usuario ana = Usuario.builder().id(1L).nome("Ana").build();
    private final Usuario bruno = Usuario.builder().id(2L).nome("Bruno").build();
    private final Usuario carla = Usuario.builder().id(3L).nome("Carla").build();

    private Despesa despesa(Usuario pagador, String valor, List<Usuario> participantes) {
        return Despesa.builder()
                .valor(new BigDecimal(valor))
                .pagoPor(pagador)
                .participantes(participantes)
                .build();
    }

    private Pagamento pagamento(Usuario pagador, Usuario recebedor, StatusPagamento status) {
        return Pagamento.builder()
                .valor(new BigDecimal("15.00"))
                .pagador(pagador)
                .recebedor(recebedor)
                .status(status)
                .build();
    }

    @Test
    @DisplayName("Divisão não exata: o centavo residual fica com quem pagou (não é redistribuído)")
    void divisaoNaoExata_centavoResidual() {
        // Ana paga 10,00 dividido entre os 3 → 10/3 = 3,33 (HALF_UP) por pessoa.
        List<Despesa> despesas = List.of(despesa(ana, "10.00", List.of(ana, bruno, carla)));

        Map<Long, BigDecimal> saldos = calculator.calcularSaldos(
                List.of(ana, bruno, carla), despesas, List.of());

        // Ana: pagou 10 − sua fatia 3,33 = +6,67
        assertEquals(0, saldos.get(1L).compareTo(new BigDecimal("6.67")));
        // Bruno e Carla: −3,33 cada
        assertEquals(0, saldos.get(2L).compareTo(new BigDecimal("-3.33")));
        assertEquals(0, saldos.get(3L).compareTo(new BigDecimal("-3.33")));

        // Residual conhecido: soma dá +0,01 (o centavo que "sobra" fica com quem pagou).
        BigDecimal soma = saldos.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, soma.compareTo(new BigDecimal("0.01")));
    }

    @Test
    @DisplayName("Uma despesa só é rateada entre os participantes do snapshot dela")
    void despesaDivideSoEntreParticipantes() {
        // Ana paga 100 dividido só entre Ana e Bruno; Carla não participou.
        List<Despesa> despesas = List.of(despesa(ana, "100.00", List.of(ana, bruno)));

        Map<Long, BigDecimal> saldos = calculator.calcularSaldos(
                List.of(ana, bruno, carla), despesas, List.of());

        assertEquals(0, saldos.get(1L).compareTo(new BigDecimal("50.00")));   // Ana +50
        assertEquals(0, saldos.get(2L).compareTo(new BigDecimal("-50.00")));  // Bruno -50
        assertEquals(0, saldos.get(3L).compareTo(BigDecimal.ZERO));           // Carla 0 (fora)
    }

    @Test
    @DisplayName("Só pagamentos CONFIRMADOS abatem a dívida")
    void soConfirmadosAbatem() {
        // Ana paga 30 dividido entre Ana e Bruno → Ana +15, Bruno -15.
        List<Despesa> despesas = List.of(despesa(ana, "30.00", List.of(ana, bruno)));

        // Bruno paga 15 a Ana, mas AGUARDANDO_CONFIRMACAO → não abate nada.
        Map<Long, BigDecimal> pendente = calculator.calcularSaldos(
                List.of(ana, bruno),
                despesas,
                List.of(pagamento(bruno, ana, StatusPagamento.AGUARDANDO_CONFIRMACAO)));
        assertEquals(0, pendente.get(1L).compareTo(new BigDecimal("15.00")));
        assertEquals(0, pendente.get(2L).compareTo(new BigDecimal("-15.00")));

        // Mesmo pagamento CONFIRMADO → zera os dois.
        Map<Long, BigDecimal> confirmado = calculator.calcularSaldos(
                List.of(ana, bruno),
                despesas,
                List.of(pagamento(bruno, ana, StatusPagamento.CONFIRMADO)));
        assertEquals(0, confirmado.get(1L).compareTo(BigDecimal.ZERO));
        assertEquals(0, confirmado.get(2L).compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("dividaMaxima: teto é o menor entre a dívida do pagador e o crédito do recebedor")
    void dividaMaxima_limitadaPeloMenor() {
        // Carla paga 60 dividido [Ana, Carla] → Ana −30, Carla +30.
        // Bruno paga 140 dividido [Ana, Bruno] → Ana −70, Bruno +70.
        // Saldos: Ana −100, Bruno +70, Carla +30.
        List<Despesa> despesas = List.of(
                despesa(carla, "60.00", List.of(ana, carla)),
                despesa(bruno, "140.00", List.of(ana, bruno)));
        List<Usuario> participantes = List.of(ana, bruno, carla);

        // Ana deve 100 no total, mas Carla só tem 30 a receber → o teto é 30.
        BigDecimal anaParaCarla = calculator.dividaMaxima(participantes, despesas, List.of(), 1L, 3L);
        assertEquals(0, anaParaCarla.compareTo(new BigDecimal("30.00")));
    }

    @Test
    @DisplayName("dividaMaxima: quem não deve não pode quitar (bloqueia acerto inventado)")
    void dividaMaxima_semDivida_ehZero() {
        // Carla paga 60 dividido [Ana, Carla] → Ana −30, Carla +30, Bruno 0.
        List<Despesa> despesas = List.of(despesa(carla, "60.00", List.of(ana, carla)));
        List<Usuario> participantes = List.of(ana, bruno, carla);

        // Bruno está zerado: não pode "quitar" nada com Carla (é o cenário de fraude do front).
        BigDecimal brunoParaCarla = calculator.dividaMaxima(participantes, despesas, List.of(), 2L, 3L);
        assertEquals(0, brunoParaCarla.compareTo(BigDecimal.ZERO));

        // Ana, que realmente deve 30 a Carla, tem teto 30.
        BigDecimal anaParaCarla = calculator.dividaMaxima(participantes, despesas, List.of(), 1L, 3L);
        assertEquals(0, anaParaCarla.compareTo(new BigDecimal("30.00")));
    }
}
