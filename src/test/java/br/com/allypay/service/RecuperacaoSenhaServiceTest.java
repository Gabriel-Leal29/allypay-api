package br.com.allypay.service;

import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.CodigoRecuperacao;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.CodigoRecuperacaoRepository;
import br.com.allypay.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RecuperacaoSenhaService - código, validade, tentativas e redefinição")
class RecuperacaoSenhaServiceTest {

    @Mock
    private CodigoRecuperacaoRepository codigoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private TentativaRecuperacaoService tentativaService;

    @InjectMocks
    private RecuperacaoSenhaService service;

    private final Usuario ana = Usuario.builder()
            .id(1L).nome("Ana").email("ana@teste.com").senha("senhaAntiga").build();

    @Test
    @DisplayName("solicitar: e-mail inexistente não envia nada (não revela se a conta existe)")
    void solicitar_usuarioInexistente_naoFazNada() {
        when(usuarioRepository.findByEmail("nao@existe.com")).thenReturn(Optional.empty());

        service.solicitar("nao@existe.com");

        verify(codigoRepository, never()).save(any());
        verify(emailService, never()).enviarCodigoRecuperacao(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("solicitar: guarda o HASH (não o código) com 8 min de validade e envia o código de 6 dígitos")
    void solicitar_usuarioExiste_salvaHashEEnvia() {
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(ana));

        service.solicitar("ana@teste.com");

        verify(codigoRepository).deleteByUsuario(ana); // mantém no máximo um código ativo

        ArgumentCaptor<CodigoRecuperacao> captor = ArgumentCaptor.forClass(CodigoRecuperacao.class);
        verify(codigoRepository).save(captor.capture());
        CodigoRecuperacao salvo = captor.getValue();
        assertEquals(0, salvo.getTentativas());
        assertEquals(64, salvo.getCodigoHash().length());          // SHA-256 hex
        assertTrue(salvo.getExpiraEm().isAfter(Instant.now()));

        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviarCodigoRecuperacao(eq("ana@teste.com"), codigoCaptor.capture(), eq(8));
        String codigo = codigoCaptor.getValue();
        assertTrue(codigo.matches("\\d{6}"));                       // código de 6 dígitos
        assertNotEquals(codigo, salvo.getCodigoHash());             // guardou o hash, não o código
    }

    @Test
    @DisplayName("fluxo completo: o código enviado por e-mail redefine a senha e revoga as sessões")
    void fluxoCompleto_codigoDoEmailRedefine() {
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(ana));

        // solicita e captura o código real que foi enviado + o registro salvo (com o hash).
        service.solicitar("ana@teste.com");
        ArgumentCaptor<CodigoRecuperacao> saveCaptor = ArgumentCaptor.forClass(CodigoRecuperacao.class);
        verify(codigoRepository).save(saveCaptor.capture());
        CodigoRecuperacao salvo = saveCaptor.getValue();
        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviarCodigoRecuperacao(eq("ana@teste.com"), codigoCaptor.capture(), eq(8));
        String codigoReal = codigoCaptor.getValue();

        when(codigoRepository.findByUsuario(ana)).thenReturn(Optional.of(salvo));
        when(passwordEncoder.encode("novaSenha123")).thenReturn("hashNovo");

        service.redefinir("ana@teste.com", codigoReal, "novaSenha123");

        assertEquals("hashNovo", ana.getSenha());       // senha trocada (hash determinístico bateu)
        verify(codigoRepository).delete(salvo);          // código consumido
        verify(refreshTokenService).revogarTodas(ana);   // encerra todas as sessões
    }

    @Test
    @DisplayName("redefinir: código expirado lança e não troca a senha")
    void redefinir_expirado_lanca() {
        CodigoRecuperacao expirado = CodigoRecuperacao.builder()
                .id(1L).usuario(ana).codigoHash("qualquer")
                .expiraEm(Instant.now().minusSeconds(1)).tentativas(0).build();
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(ana));
        when(codigoRepository.findByUsuario(ana)).thenReturn(Optional.of(expirado));

        assertThrows(RegraNegocioException.class,
                () -> service.redefinir("ana@teste.com", "123456", "novaSenha123"));
        verify(usuarioRepository, never()).save(any());
        verify(refreshTokenService, never()).revogarTodas(any());
    }

    @Test
    @DisplayName("redefinir: estourou o limite de tentativas lança antes mesmo de checar o código")
    void redefinir_maxTentativas_lanca() {
        CodigoRecuperacao travado = CodigoRecuperacao.builder()
                .id(1L).usuario(ana).codigoHash("qualquer")
                .expiraEm(Instant.now().plusSeconds(300)).tentativas(5).build();
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(ana));
        when(codigoRepository.findByUsuario(ana)).thenReturn(Optional.of(travado));

        assertThrows(RegraNegocioException.class,
                () -> service.redefinir("ana@teste.com", "123456", "novaSenha123"));
        verify(tentativaService, never()).registrarFalha(anyLong()); // sai antes da checagem do código
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("redefinir: código errado conta a tentativa (transação à parte) e lança")
    void redefinir_codigoErrado_registraFalha() {
        CodigoRecuperacao codigo = CodigoRecuperacao.builder()
                .id(7L).usuario(ana).codigoHash("hash-que-nao-bate")
                .expiraEm(Instant.now().plusSeconds(300)).tentativas(0).build();
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(ana));
        when(codigoRepository.findByUsuario(ana)).thenReturn(Optional.of(codigo));

        assertThrows(RegraNegocioException.class,
                () -> service.redefinir("ana@teste.com", "000000", "novaSenha123"));
        verify(tentativaService).registrarFalha(7L);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("redefinir: e-mail inexistente lança mensagem genérica (não revela a conta)")
    void redefinir_usuarioInexistente_lanca() {
        when(usuarioRepository.findByEmail("nao@existe.com")).thenReturn(Optional.empty());

        assertThrows(RegraNegocioException.class,
                () -> service.redefinir("nao@existe.com", "123456", "novaSenha123"));
    }
}
