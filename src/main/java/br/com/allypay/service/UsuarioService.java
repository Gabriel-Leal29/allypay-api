package br.com.allypay.service;

import br.com.allypay.dto.usuario.AlterarSenhaRequest;
import br.com.allypay.dto.usuario.AtualizarPerfilRequest;
import br.com.allypay.dto.usuario.PerfilResponse;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.mapper.FotoPerfilResolver;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.geometry.Positions;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final S3Service s3Service;
    private final FotoPerfilResolver fotoPerfilResolver;

    // Teto de dimensões da imagem antes de decodificar: barra "decompression bombs"
    private static final long MAX_PIXELS = 40_000_000L;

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

        byte[] original = lerBytes(arquivo);
        validarDimensoes(original); // barra a "bomba" ANTES de decodificar
        byte[] imagem = redimensionar(original);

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

    private byte[] lerBytes(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new RegraNegocioException("Não foi possível ler o arquivo enviado.");
        }
    }

    private void validarDimensoes(byte[] bytes) {
        validarDimensoes(bytes, MAX_PIXELS);
    }

    void validarDimensoes(byte[] bytes, long maxPixels) {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new RegraNegocioException("Arquivo não é uma imagem válida.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > maxPixels) {
                    throw new RegraNegocioException("Imagem com dimensões muito grandes.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new RegraNegocioException("Não foi possível ler a imagem.");
        }
    }

    private byte[] redimensionar(byte[] original) {
        try {
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            Thumbnails.of(new ByteArrayInputStream(original))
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
        return new PerfilResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                fotoPerfilResolver.urlDaFoto(usuario)
        );
    }
}
