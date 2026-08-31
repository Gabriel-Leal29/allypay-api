package br.com.allypay.service;

import br.com.allypay.dto.usuario.AlterarSenhaRequest;
import br.com.allypay.dto.usuario.AtualizarPerfilRequest;
import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.geometry.Positions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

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

    public PerfilResponse atualizarFoto(Usuario usuario, MultipartFile arquivo) {
        validarImagem(arquivo);

        byte[] imagem = redimensionar(arquivo);

        String chaveAntiga = usuario.getFotoChave();
        String novaChave = "usuarios/" + usuario.getId() + "/" + UUID.randomUUID() + ".jpg";

        s3Service.enviar(novaChave, imagem, "image/jpeg");

        usuario.setFotoChave(novaChave);
        usuarioRepository.save(usuario);

        // Remove a foto anterior só depois de gravar a nova (best-effort).
        if (chaveAntiga != null) {
            s3Service.remover(chaveAntiga);
        }

        return toResponse(usuario);
    }

    public void removerFoto(Usuario usuario) {
        String chave = usuario.getFotoChave();
        if (chave == null) {
            return;
        }

        usuario.setFotoChave(null);
        usuarioRepository.save(usuario);
        s3Service.remover(chave);
    }

    private void validarImagem(MultipartFile arquivo) {
        if (!s3Service.estaConfigurado()) {
            throw new RegraNegocioException("Upload de foto indisponível: armazenamento não configurado.");
        }
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraNegocioException("Envie um arquivo de imagem.");
        }
        String tipo = arquivo.getContentType();
        if (tipo == null || !(tipo.equalsIgnoreCase("image/jpeg") || tipo.equalsIgnoreCase("image/png"))) {
            throw new RegraNegocioException("Formato inválido. Envie uma imagem JPEG ou PNG.");
        }
    }

    private byte[] redimensionar(MultipartFile arquivo) {
        try {
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            Thumbnails.of(arquivo.getInputStream())
                    .size(256, 256)
                    .crop(Positions.CENTER)
                    .outputFormat("jpg")
                    .toOutputStream(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new RegraNegocioException("Não foi possível processar a imagem enviada.");
        }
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
