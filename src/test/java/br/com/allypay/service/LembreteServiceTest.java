package br.com.allypay.service;

import br.com.allypay.dto.lembrete.LembreteRequest;
import br.com.allypay.event.LembreteEvent;
import br.com.allypay.exception.LimiteExcedidoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Lembrete;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.LembreteRepository;
import br.com.allypay.repository.PagamentoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LembreteService - envio de lembrete de dívida")
class LembreteServiceTest {

    @Mock private GrupoValidator grupoValidator;
    @Mock private UsuarioValidator usuarioValidator;
    @Mock private DespesaRepository despesaRepository;
    @Mock private PagamentoRepository pagamentoRepository;
    @Mock private LembreteRepository lembreteRepository;
    @Mock private SaldoCalculator saldoCalculator;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private LembreteService lembreteService;

    private Usuario credor;   // id 1 — tem a receber
    private Usuario devedor;  // id 2 — deve
    private Grupo grupo;      // id 10

    @BeforeEach
    void setUp() {
        credor = Usuario.builder().id(1L).nome("Gabriel").ativo(true).build();
        devedor = Usuario.builder().id(2L).nome("Bruna").ativo(true).build();
        grupo = Grupo.builder().id(10L).nomeGrupo("Viagem").build();
        grupo.getParticipantes().addAll(List.of(credor, devedor));

        lenient().when(grupoValidator.validarParticipante(10L, credor)).thenReturn(grupo);
        lenient().when(usuarioValidator.buscarPorId(2L)).thenReturn(devedor);
    }

    private void comDivida(String valor) {
        when(saldoCalculator.dividaMaxima(anyList(), anyList(), anyList(), eq(2L), eq(1L)))
                .thenReturn(new BigDecimal(valor));
    }

    @Test
    @DisplayName("com dívida e dentro do limite: salva o lembrete e publica o evento de push")
    void comDivida_enviaEPublica() {
        comDivida("17.00");
        when(lembreteRepository.existsByGrupoAndCredorAndDevedorAndEnviadoEmAfter(
                eq(grupo), eq(credor), eq(devedor), any(Instant.class))).thenReturn(false);

        lembreteService.enviar(10L, new LembreteRequest(2L), credor);

        verify(lembreteRepository).save(any(Lembrete.class));
        verify(eventPublisher).publishEvent(any(LembreteEvent.class));
    }

    @Test
    @DisplayName("sem dívida do devedor para o credor: 400 e não dispara nada")
    void semDivida_lanca400() {
        comDivida("0.00");

        assertThrows(RegraNegocioException.class,
                () -> lembreteService.enviar(10L, new LembreteRequest(2L), credor));
        verify(lembreteRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("segundo lembrete no mesmo dia para o mesmo trio: 429 e não dispara nada")
    void segundoNoMesmoDia_lanca429() {
        comDivida("17.00");
        when(lembreteRepository.existsByGrupoAndCredorAndDevedorAndEnviadoEmAfter(
                eq(grupo), eq(credor), eq(devedor), any(Instant.class))).thenReturn(true);

        assertThrows(LimiteExcedidoException.class,
                () -> lembreteService.enviar(10L, new LembreteRequest(2L), credor));
        verify(lembreteRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("devedor com conta excluída (inativo): 400, sem nem checar dívida")
    void devedorInativo_lanca400() {
        devedor.setAtivo(false);

        assertThrows(RegraNegocioException.class,
                () -> lembreteService.enviar(10L, new LembreteRequest(2L), credor));
        verify(saldoCalculator, never()).dividaMaxima(any(), any(), any(), any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("lembrar a si mesmo: 400")
    void lembrarSiMesmo_lanca400() {
        when(usuarioValidator.buscarPorId(1L)).thenReturn(credor); // devedorId = o próprio credor

        assertThrows(RegraNegocioException.class,
                () -> lembreteService.enviar(10L, new LembreteRequest(1L), credor));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("devedor fora do grupo: 400")
    void devedorForaDoGrupo_lanca400() {
        Usuario forasteiro = Usuario.builder().id(3L).nome("Carlos").ativo(true).build();
        when(usuarioValidator.buscarPorId(3L)).thenReturn(forasteiro);

        assertThrows(RegraNegocioException.class,
                () -> lembreteService.enviar(10L, new LembreteRequest(3L), credor));
        verify(eventPublisher, never()).publishEvent(any());
    }
}
