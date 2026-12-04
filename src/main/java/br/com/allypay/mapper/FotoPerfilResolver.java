package br.com.allypay.mapper;

import br.com.allypay.model.Usuario;
import br.com.allypay.service.S3Service;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class FotoPerfilResolver {

    private final S3Service s3Service;

    @Value("${app.aws.foto.url-validade-minutos:60}")
    private long urlValidadeMinutos;

    /** URL assinada da foto, ou null se o usuário não tem foto ou o S3 não está configurado. */
    public String urlDaFoto(Usuario usuario) {
        if (usuario == null || usuario.getFotoChave() == null || !s3Service.estaConfigurado()) {
            return null;
        }
        return s3Service.gerarUrlLeitura(
                usuario.getFotoChave(), Duration.ofMinutes(urlValidadeMinutos));
    }
}
