package br.com.allypay.service;

import br.com.allypay.event.ConviteEvent;
import br.com.allypay.exception.AcessoNegadoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Convite;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.StatusConvite;
import br.com.allypay.model.Usuario;
import br.com.allypay.mapper.UsuarioResumoMapper;
import br.com.allypay.repository.ConviteRepository;
import br.com.allypay.repository.GrupoRepository;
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

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ConviteService - convite, aceite e recusa")
class ConviteServiceTest {

    @Mock private GrupoValidator grupoValidator;
    @Mock private UsuarioValidator usuarioValidator;
    @Mock private GrupoRepository grupoRepository;
    @Mock private ConviteRepository conviteRepository;
    @Mock private UsuarioResumoMapper usuarioResumoMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private ConviteService conviteService;

    private Usuario dono;       // id 1 — dono do grupo
    private Usuario convidado;  // id 2
    private Usuario outro;      // id 3
    private Grupo grupo;        // id 10, dono = Ana

    @BeforeEach
    void setUp() {
        dono = Usuario.builder().id(1L).nome("Ana").ativo(true).build();
        convidado = Usuario.builder().id(2L).nome("Bruno").ativo(true).build();
        outro = Usuario.builder().id(3L).nome("Carla").ativo(true).build();
        grupo = Grupo.builder().id(10L).nomeGrupo("Viagem").criadoPor(dono).build();
        grupo.getParticipantes().add(dono);
    }

    private Convite convitePendente() {
        return Convite.builder()
                .id(99L).grupo(grupo).convidado(convidado).convidadoPor(dono)
                .status(StatusConvite.PENDENTE).criadoEm(Instant.now())
                .build();
    }

    @Test
    @DisplayName("convidar: dono convida não-membro → salva o convite e dispara o push")
    void convidar_sucesso() {
        when(grupoValidator.validarParticipante(10L, dono)).thenReturn(grupo);
        when(usuarioValidator.buscarPorEmail("bruno@teste.com")).thenReturn(convidado);
        when(conviteRepository.existsByGrupoAndConvidadoAndStatus(grupo, convidado, StatusConvite.PENDENTE))
                .thenReturn(false);
        when(conviteRepository.save(any(Convite.class))).thenAnswer(inv -> inv.getArgument(0));

        conviteService.convidar(10L, "bruno@teste.com", dono);

        verify(conviteRepository).save(any(Convite.class));
        verify(eventPublisher).publishEvent(any(ConviteEvent.class));
    }

    @Test
    @DisplayName("convidar: quem não é dono recebe 403 (e nada é criado)")
    void convidar_naoDono_lanca403() {
        when(grupoValidator.validarParticipante(10L, outro)).thenReturn(grupo); // Carla participa mas não é dona

        assertThrows(AcessoNegadoException.class,
                () -> conviteService.convidar(10L, "bruno@teste.com", outro));
        verify(conviteRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("convidar: usuário que já é membro → 400")
    void convidar_jaMembro_lanca400() {
        when(grupoValidator.validarParticipante(10L, dono)).thenReturn(grupo);
        when(usuarioValidator.buscarPorEmail("bruno@teste.com")).thenReturn(convidado);
        doThrow(new RegraNegocioException("Usuário já pertence ao grupo."))
                .when(grupoValidator).validarUsuarioNaoPertence(grupo, convidado);

        assertThrows(RegraNegocioException.class,
                () -> conviteService.convidar(10L, "bruno@teste.com", dono));
        verify(conviteRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("convidar: já existe convite pendente para a pessoa → 400")
    void convidar_duplicado_lanca400() {
        when(grupoValidator.validarParticipante(10L, dono)).thenReturn(grupo);
        when(usuarioValidator.buscarPorEmail("bruno@teste.com")).thenReturn(convidado);
        when(conviteRepository.existsByGrupoAndConvidadoAndStatus(grupo, convidado, StatusConvite.PENDENTE))
                .thenReturn(true);

        assertThrows(RegraNegocioException.class,
                () -> conviteService.convidar(10L, "bruno@teste.com", dono));
        verify(conviteRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("aceitar: o convidado entra no grupo e o convite vira ACEITO")
    void aceitar_sucesso() {
        Convite convite = convitePendente();
        when(conviteRepository.findById(99L)).thenReturn(Optional.of(convite));

        conviteService.aceitar(99L, convidado);

        assertTrue(grupo.getParticipantes().stream().anyMatch(u -> u.getId().equals(2L)),
                "o convidado deve ter entrado no grupo");
        verify(grupoRepository).save(grupo);
        assertEquals(StatusConvite.ACEITO, convite.getStatus());
        verify(conviteRepository).save(convite);
    }

    @Test
    @DisplayName("aceitar: convite que não é seu → 403 (ninguém entra)")
    void aceitar_conviteDeOutro_lanca403() {
        Convite convite = convitePendente(); // convidado = Bruno
        when(conviteRepository.findById(99L)).thenReturn(Optional.of(convite));

        assertThrows(AcessoNegadoException.class,
                () -> conviteService.aceitar(99L, outro)); // Carla tentando aceitar
        verify(grupoRepository, never()).save(any());
    }

    @Test
    @DisplayName("aceitar: convite já respondido → 400")
    void aceitar_jaRespondido_lanca400() {
        Convite convite = convitePendente();
        convite.setStatus(StatusConvite.ACEITO);
        when(conviteRepository.findById(99L)).thenReturn(Optional.of(convite));

        assertThrows(RegraNegocioException.class,
                () -> conviteService.aceitar(99L, convidado));
        verify(grupoRepository, never()).save(any());
    }

    @Test
    @DisplayName("recusar: marca RECUSADO e NÃO adiciona ninguém ao grupo")
    void recusar_sucesso() {
        Convite convite = convitePendente();
        when(conviteRepository.findById(99L)).thenReturn(Optional.of(convite));

        conviteService.recusar(99L, convidado);

        assertEquals(StatusConvite.RECUSADO, convite.getStatus());
        verify(conviteRepository).save(convite);
        verify(grupoRepository, never()).save(any()); // ninguém entrou
    }
}
