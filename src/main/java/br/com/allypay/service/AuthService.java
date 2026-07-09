package br.com.allypay.service;

import br.com.allypay.dto.login.LoginRequest;
import br.com.allypay.dto.login.LoginResponse;
import br.com.allypay.dto.login.RegisterRequest;
import br.com.allypay.exception.RegraNegocioException;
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
        Usuario user = usuarioValidator.buscarPorEmail(request.email());

        if(!passwordEncoder.matches(request.senha(), user.getSenha())){
            throw new RegraNegocioException("Senha inválida!");
        }

        String token = jwtService.gerarToken(user.getEmail());

        return new LoginResponse(token);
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
