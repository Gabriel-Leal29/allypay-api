package br.com.allypay.service;

import br.com.allypay.dto.despesa.ParticipanteResumoResponse;
import br.com.allypay.dto.despesa.ResumoGrupoResponse;
import br.com.allypay.dto.divida.DividaResponse;
import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.mapper.UsuarioResumoMapper;
import br.com.allypay.model.Despesa;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.DespesaRepository;
import br.com.allypay.repository.GrupoRepository;
import br.com.allypay.repository.PagamentoRepository;
import br.com.allypay.validation.GrupoValidator;
import br.com.allypay.validation.UsuarioValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("GrupoService - resumo financeiro e cálculo de dívidas")
class GrupoServiceTest {

    @Mock
    private GrupoValidator grupoValidator;
    @Mock
    private UsuarioValidator usuarioValidator;
    @Mock
    private GrupoRepository grupoRepository;
    @Mock
    private DespesaRepository despesaRepository;
    @Mock
    private PagamentoRepository pagamentoRepository;
    @Spy
    private SaldoCalculator saldoCalculator = new SaldoCalculator();
    @Mock
    private UsuarioResumoMapper usuarioResumoMapper;

    @InjectMocks
    private GrupoService grupoService;

    private Usuario ana;
    private Usuario bruno;
    private Usuario carla;
    private Grupo grupo;

    @BeforeEach
    void setUp() {
        ana = Usuario.builder().id(1L).nome("Ana").email("ana@teste.com").build();
        bruno = Usuario.builder().id(2L).nome("Bruno").email("bruno@teste.com").build();
        carla = Usuario.builder().id(3L).nome("Carla").email("carla@teste.com").build();

        grupo = Grupo.builder().id(10L).nomeGrupo("República").build();
        grupo.getParticipantes().addAll(List.of(ana, bruno, carla));

        // O mapper é testado à parte; aqui só devolve o resumo com id/nome (foto não importa no cálculo).
        lenient().when(usuarioResumoMapper.toResumo(any())).thenAnswer(invocacao -> {
            Usuario u = invocacao.getArgument(0);
            return u == null ? null : new UsuarioResumoResponse(u.getId(), u.getNome(), null, u.isAtivo());
        });
    }

    // Despesa dividida entre todos os membros do grupo (comportamento padrão).
    private Despesa despesa(Usuario pagador, String valor) {
        return despesaEntre(pagador, valor, List.of(ana, bruno, carla));
    }

    // Despesa com um snapshot específico de participantes (para testar entrada/saída de membros).
    private Despesa despesaEntre(Usuario pagador, String valor, List<Usuario> participantes) {
        return Despesa.builder()
                .descricao("Despesa")
                .valor(new BigDecimal(valor))
                .grupo(grupo)
                .pagoPor(pagador)
                .participantes(participantes)
                .build();
    }

    @Test
    @DisplayName("Divide o total igualmente e aponta quem deve pagar para quem")
    void calcularDividas_deveApontarDevedoresParaCredor() {
        // Ana pagou 90; Bruno e Carla nada. Total 90 / 3 = 30 por pessoa.
        when(grupoValidator.validarParticipante(anyLong(), any())).thenReturn(grupo);
        when(despesaRepository.findByGrupo(grupo))
                .thenReturn(List.of(despesa(ana, "90.00")));
        when(pagamentoRepository.findByGrupo(grupo)).thenReturn(List.of());

        List<DividaResponse> dividas = grupoService.calcularDividas(10L, ana);

        assertEquals(2, dividas.size());

        // Bruno -> Ana : 30
        assertEquals(2L, dividas.get(0).devedor().id());
        assertEquals(1L, dividas.get(0).credor().id());
        assertEquals(0, dividas.get(0).valor().compareTo(new BigDecimal("30.00")));

        // Carla -> Ana : 30
        assertEquals(3L, dividas.get(1).devedor().id());
        assertEquals(1L, dividas.get(1).credor().id());
        assertEquals(0, dividas.get(1).valor().compareTo(new BigDecimal("30.00")));
    }

    @Test
    @DisplayName("Sem despesas não há dívidas")
    void calcularDividas_semDespesas_retornaListaVazia() {
        when(grupoValidator.validarParticipante(anyLong(), any())).thenReturn(grupo);
        when(despesaRepository.findByGrupo(grupo)).thenReturn(List.of());
        when(pagamentoRepository.findByGrupo(grupo)).thenReturn(List.of());

        assertTrue(grupoService.calcularDividas(10L, ana).isEmpty());
    }

    @Test
    @DisplayName("Resumo calcula total, valor por pessoa e saldo individual")
    void obterResumo_deveCalcularSaldos() {
        // Ana pagou 60, Bruno pagou 30, Carla nada. Total 90 / 3 = 30.
        when(grupoValidator.validarParticipante(anyLong(), any())).thenReturn(grupo);
        when(despesaRepository.findByGrupo(grupo)).thenReturn(List.of(
                despesa(ana, "60.00"),
                despesa(bruno, "30.00")
        ));
        when(pagamentoRepository.findByGrupo(grupo)).thenReturn(List.of());

        ResumoGrupoResponse resumo = grupoService.obterResumo(10L, ana);

        assertEquals(0, resumo.totalDespesas().compareTo(new BigDecimal("90.00")));
        assertEquals(0, resumo.valorPorPessoa().compareTo(new BigDecimal("30.00")));

        ParticipanteResumoResponse resumoAna = resumo.participantes().stream()
                .filter(p -> p.usuario().id().equals(1L))
                .findFirst().orElseThrow();
        // Ana pagou 60, cabia 30 -> saldo +30
        assertEquals(0, resumoAna.pagou().compareTo(new BigDecimal("60.00")));
        assertEquals(0, resumoAna.saldo().compareTo(new BigDecimal("30.00")));

        ParticipanteResumoResponse resumoCarla = resumo.participantes().stream()
                .filter(p -> p.usuario().id().equals(3L))
                .findFirst().orElseThrow();
        // Carla não pagou -> saldo -30
        assertEquals(0, resumoCarla.saldo().compareTo(new BigDecimal("-30.00")));
    }

    @Test
    @DisplayName("Despesa só divide entre os participantes do snapshot (quem não participou não deve)")
    void obterResumo_despesaNaoDivideParaQuemNaoParticipa() {
        // Ana pagou 100, mas a despesa foi dividida SÓ entre Ana e Bruno (Carla não participou).
        // Cada um dos dois cabe 50; Carla não deve nada por essa despesa.
        when(grupoValidator.validarParticipante(anyLong(), any())).thenReturn(grupo);
        when(despesaRepository.findByGrupo(grupo)).thenReturn(List.of(
                despesaEntre(ana, "100.00", List.of(ana, bruno))
        ));
        when(pagamentoRepository.findByGrupo(grupo)).thenReturn(List.of());

        ResumoGrupoResponse resumo = grupoService.obterResumo(10L, ana);

        // Ana pagou 100, cabia 50 -> +50
        ParticipanteResumoResponse resumoAna = resumo.participantes().stream()
                .filter(p -> p.usuario().id().equals(1L)).findFirst().orElseThrow();
        assertEquals(0, resumoAna.saldo().compareTo(new BigDecimal("50.00")));

        // Bruno cabia 50 -> -50
        ParticipanteResumoResponse resumoBruno = resumo.participantes().stream()
                .filter(p -> p.usuario().id().equals(2L)).findFirst().orElseThrow();
        assertEquals(0, resumoBruno.saldo().compareTo(new BigDecimal("-50.00")));

        // Carla não participou da despesa -> saldo 0
        ParticipanteResumoResponse resumoCarla = resumo.participantes().stream()
                .filter(p -> p.usuario().id().equals(3L)).findFirst().orElseThrow();
        assertEquals(0, resumoCarla.saldo().compareTo(BigDecimal.ZERO));
    }
}
