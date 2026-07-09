package br.com.allypay.service;

import br.com.allypay.dto.login.LoginRequest;
import br.com.allypay.dto.login.LoginResponse;
import br.com.allypay.dto.login.RegisterRequest;
import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.exception.CredenciaisInvalidasException;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.UsuarioRepository;
import br.com.allypay.security.JwtService;
import br.com.allypay.validation.UsuarioValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioValidator usuarioValidator;

    public LoginResponse login(LoginRequest request){
        Usuario user = usuarioRepository.findByEmail(request.email())
                .orElseThrow(() -> new CredenciaisInvalidasException("Credenciais inválidas."));

        if (!passwordEncoder.matches(request.senha(), user.getSenha())) {
            throw new CredenciaisInvalidasException("Credenciais inválidas.");
        }

        String token = jwtService.gerarToken(user.getEmail());

        return new LoginResponse(
                token,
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
