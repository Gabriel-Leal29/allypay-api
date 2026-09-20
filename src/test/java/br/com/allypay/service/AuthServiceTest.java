package br.com.allypay.service;

import br.com.allypay.dto.login.LoginRequest;
import br.com.allypay.dto.login.LoginResponse;
import br.com.allypay.dto.login.RefreshRequest;
import br.com.allypay.dto.login.RegisterRequest;
import br.com.allypay.exception.CredenciaisInvalidasException;
import br.com.allypay.model.RefreshToken;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.UsuarioRepository;
import br.com.allypay.security.JwtService;
import br.com.allypay.validation.UsuarioValidator;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService - login, rotação de refresh e bloqueio de conta inativa")
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private UsuarioValidator usuarioValidator;
    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private AuthService authService;

    private Usuario ativo(boolean ativo) {
        return Usuario.builder()
                .id(1L).nome("Ana").email("ana@teste.com").senha("hash").ativo(ativo)
                .build();
    }

    @Test
    @DisplayName("login: credenciais corretas devolvem token + refreshToken")
    void login_sucesso() {
        Usuario user = ativo(true);
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("senha123", "hash")).thenReturn(true);
        when(jwtService.gerarToken("ana@teste.com")).thenReturn("jwt");
        when(refreshTokenService.gerar(user)).thenReturn("refresh");

        LoginResponse resp = authService.login(new LoginRequest("ana@teste.com", "senha123"));

        assertEquals("jwt", resp.token());
        assertEquals("refresh", resp.refreshToken());
    }

    @Test
    @DisplayName("login: e-mail inexistente lança CredenciaisInvalidasException (sem sessão)")
    void login_emailInexistente() {
        when(usuarioRepository.findByEmail("nao@existe.com")).thenReturn(Optional.empty());

        assertThrows(CredenciaisInvalidasException.class,
                () -> authService.login(new LoginRequest("nao@existe.com", "x")));
        verify(refreshTokenService, never()).gerar(any());
    }

    @Test
    @DisplayName("login: senha errada lança CredenciaisInvalidasException")
    void login_senhaErrada() {
        Usuario user = ativo(true);
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);

        assertThrows(CredenciaisInvalidasException.class,
                () -> authService.login(new LoginRequest("ana@teste.com", "errada")));
        verify(refreshTokenService, never()).gerar(any());
    }

    @Test
    @DisplayName("login: conta excluída (inativa) lança CredenciaisInvalidasException, mesmo com senha certa")
    void login_contaInativa() {
        Usuario user = ativo(false);
        when(usuarioRepository.findByEmail("ana@teste.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("senha123", "hash")).thenReturn(true);

        assertThrows(CredenciaisInvalidasException.class,
                () -> authService.login(new LoginRequest("ana@teste.com", "senha123")));
        verify(refreshTokenService, never()).gerar(any()); // não emite sessão para inativo
    }

    @Test
    @DisplayName("refresh: rotaciona — revoga o token usado e emite um par novo")
    void refresh_rotaciona() {
        Usuario user = ativo(true);
        RefreshToken atual = RefreshToken.builder()
                .id(5L).usuario(user).tokenHash("h")
                .expiraEm(Instant.now().plusSeconds(60)).build();
        when(refreshTokenService.validar("old-raw")).thenReturn(atual);
        when(jwtService.gerarToken("ana@teste.com")).thenReturn("jwt2");
        when(refreshTokenService.gerar(user)).thenReturn("refresh2");

        LoginResponse resp = authService.refresh(new RefreshRequest("old-raw"));

        verify(refreshTokenService).revogar(atual); // o token usado é revogado (rotação)
        assertEquals("jwt2", resp.token());
        assertEquals("refresh2", resp.refreshToken());
    }

    @Test
    @DisplayName("refresh: conta inativa revoga o token e lança, sem emitir novo")
    void refresh_contaInativa() {
        Usuario user = ativo(false);
        RefreshToken atual = RefreshToken.builder()
                .id(5L).usuario(user).tokenHash("h")
                .expiraEm(Instant.now().plusSeconds(60)).build();
        when(refreshTokenService.validar("old-raw")).thenReturn(atual);

        assertThrows(CredenciaisInvalidasException.class,
                () -> authService.refresh(new RefreshRequest("old-raw")));
        verify(refreshTokenService).revogar(atual);
        verify(refreshTokenService, never()).gerar(any());
    }

    @Test
    @DisplayName("logout: revoga a sessão de forma idempotente")
    void logout_revogaSeExistir() {
        authService.logout(new RefreshRequest("raw"));
        verify(refreshTokenService).revogarSeExistir("raw");
    }

    @Test
    @DisplayName("register: valida disponibilidade do e-mail e salva com a senha já codificada")
    void register_salvaComSenhaCodificada() {
        when(passwordEncoder.encode("senha123")).thenReturn("hashed");

        authService.register(new RegisterRequest("Ana", "ana@teste.com", "senha123"));

        verify(usuarioValidator).validarEmailDisponivel("ana@teste.com");
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario salvo = captor.getValue();
        assertEquals("Ana", salvo.getNome());
        assertEquals("ana@teste.com", salvo.getEmail());
        assertEquals("hashed", salvo.getSenha()); // nunca guarda a senha em texto puro
    }
}
