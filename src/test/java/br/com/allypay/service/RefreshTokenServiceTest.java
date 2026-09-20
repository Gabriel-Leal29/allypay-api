package br.com.allypay.service;

import br.com.allypay.exception.CredenciaisInvalidasException;
import br.com.allypay.model.RefreshToken;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RefreshTokenService - emissão, validação e revogação de sessões")
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService service;

    private final Usuario ana = Usuario.builder().id(1L).nome("Ana").email("ana@teste.com").build();

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(refreshTokenRepository);
        // @Value normalmente injeta isto; no teste unitário setamos na mão (30 dias).
        ReflectionTestUtils.setField(service, "refreshExpirationMs", 2_592_000_000L);
    }

    @Test
    @DisplayName("gerar: persiste o HASH (nunca o token cru) e higieniza sessões expiradas")
    void gerar_guardaHashEHigienizaExpirados() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);

        String tokenCru = service.gerar(ana);

        // Antes de emitir, limpa os expirados do usuário.
        verify(refreshTokenRepository).deleteByUsuarioAndExpiraEmBefore(eq(ana), any(Instant.class));

        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken salvo = captor.getValue();

        assertTrue(tokenCru != null && !tokenCru.isBlank());
        assertNotEquals(tokenCru, salvo.getTokenHash());       // guardou o hash, não o token
        assertEquals(64, salvo.getTokenHash().length());       // SHA-256 em hex = 64 chars
        assertEquals(ana, salvo.getUsuario());
        assertTrue(salvo.getExpiraEm().isAfter(Instant.now())); // expira no futuro
    }

    @Test
    @DisplayName("validar: token correto é aceito (o hash do token cru bate com o guardado)")
    void validar_tokenValido_retorna() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        String tokenCru = service.gerar(ana);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken salvo = captor.getValue(); // já tem expiraEm no futuro

        when(refreshTokenRepository.findByTokenHash(salvo.getTokenHash()))
                .thenReturn(Optional.of(salvo));

        // Se validar encontra pelo hash de tokenCru, então hash(tokenCru) == hash guardado (determinístico).
        assertSame(salvo, service.validar(tokenCru));
    }

    @Test
    @DisplayName("validar: token inexistente lança CredenciaisInvalidasException")
    void validar_naoEncontrado_lanca() {
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThrows(CredenciaisInvalidasException.class, () -> service.validar("token-qualquer"));
    }

    @Test
    @DisplayName("validar: token expirado é apagado e lança CredenciaisInvalidasException")
    void validar_expirado_deletaELanca() {
        RefreshToken expirado = RefreshToken.builder()
                .id(9L).usuario(ana).tokenHash("hash-antigo")
                .expiraEm(Instant.now().minusSeconds(1))
                .build();
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(expirado));

        assertThrows(CredenciaisInvalidasException.class, () -> service.validar("token-expirado"));
        verify(refreshTokenRepository).delete(expirado);
    }

    @Test
    @DisplayName("revogarTodas: apaga todas as sessões do usuário")
    void revogarTodas_deletaPorUsuario() {
        service.revogarTodas(ana);
        verify(refreshTokenRepository).deleteByUsuario(ana);
    }

    @Test
    @DisplayName("revogarSeExistir: apaga se achar, e é no-op se não achar (logout idempotente)")
    void revogarSeExistir_idempotente() {
        RefreshToken token = RefreshToken.builder().id(3L).usuario(ana).tokenHash("h").build();
        when(refreshTokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(token))   // 1ª chamada: existe
                .thenReturn(Optional.empty());     // 2ª chamada: não existe

        service.revogarSeExistir("raw");           // existe → deleta
        service.revogarSeExistir("raw");           // não existe → no-op

        // Só a primeira chamada deletou; a segunda não fez nada (idempotente).
        verify(refreshTokenRepository, times(1)).delete(token);
    }
}
