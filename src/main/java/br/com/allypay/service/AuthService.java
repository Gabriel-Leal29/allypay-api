package br.com.allypay.service;

import br.com.allypay.dto.login.LoginRequest;
import br.com.allypay.dto.login.LoginResponse;
import br.com.allypay.dto.login.RefreshRequest;
import br.com.allypay.dto.login.RegisterRequest;
import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.exception.CredenciaisInvalidasException;
import br.com.allypay.model.RefreshToken;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.UsuarioRepository;
import br.com.allypay.security.JwtService;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioValidator usuarioValidator;

    public LoginResponse login(LoginRequest request){
        Usuario user = usuarioRepository.findByEmail(request.email())
                .orElseThrow(() -> new CredenciaisInvalidasException("Credenciais inválidas."));

        if (!passwordEncoder.matches(request.senha(), user.getSenha())) {
            throw new CredenciaisInvalidasException("Credenciais inválidas.");
        }

        return montarSessao(user);
    }

    @Transactional
    public LoginResponse refresh(RefreshRequest request) {
        RefreshToken atual = refreshTokenService.validar(request.refreshToken());
        Usuario user = atual.getUsuario();

        // Rotação: o token usado é revogado e uma nova sessão é emitida.
        refreshTokenService.revogar(atual);

        return montarSessao(user);
    }

    @Transactional
    public void logout(RefreshRequest request) {
        // Idempotente: revogar uma sessão já encerrada não é erro.
        refreshTokenService.revogarSeExistir(request.refreshToken());
    }

    private LoginResponse montarSessao(Usuario user) {
        return new LoginResponse(
                jwtService.gerarToken(user.getEmail()),
                refreshTokenService.gerar(user),
                new PerfilResponse(user.getId(), user.getNome(), user.getEmail())
        );
    }

    public void register(RegisterRequest request) {

        usuarioValidator.validarEmailDisponivel(request.email());

        Usuario user = Usuario.builder()
                .nome(request.name())
                .email(request.email())
                .senha(passwordEncoder.encode(request.password()))
                .build();

        usuarioRepository.save(user);
    }


}
