package br.com.allypay.service;

import br.com.allypay.dto.usuario.AlterarSenhaRequest;
import br.com.allypay.dto.usuario.AtualizarPerfilRequest;
import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final S3Service s3Service;

    @Value("${app.aws.foto.url-validade-minutos:60}")
    private long urlValidadeMinutos;

    public PerfilResponse perfil(Usuario usuario) {
        return toResponse(usuario);
    }

    public PerfilResponse atualizarNome(Usuario usuario, AtualizarPerfilRequest request) {
        usuario.setNome(request.nome());
        return toResponse(usuarioRepository.save(usuario));
    }

    @Transactional
    public void alterarSenha(Usuario usuario, AlterarSenhaRequest request) {
        // Exige a senha atual: sem isso, quem roubar um token troca a senha da vítima.
        // Senha errada é RegraNegocioException (400), NUNCA 401 — o app trata 401 como token
        // inválido e mandaria o usuário para o refresh/login.
        if (!passwordEncoder.matches(request.senhaAtual(), usuario.getSenha())) {
            throw new RegraNegocioException("Senha atual incorreta.");
        }

        usuario.setSenha(passwordEncoder.encode(request.senhaNova()));
        usuarioRepository.save(usuario);

        // Revoga todas as sessões — o usuário refaz o login em todos os aparelhos.
        refreshTokenService.revogarTodas(usuario);
    }

    private PerfilResponse toResponse(Usuario usuario) {
        String fotoUrl = null;
        if (usuario.getFotoChave() != null && s3Service.estaConfigurado()) {
            fotoUrl = s3Service.gerarUrlLeitura(
                    usuario.getFotoChave(), Duration.ofMinutes(urlValidadeMinutos));
        }

        return new PerfilResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                fotoUrl
        );
    }
}
