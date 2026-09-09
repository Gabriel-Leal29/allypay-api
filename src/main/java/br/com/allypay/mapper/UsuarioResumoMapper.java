package br.com.allypay.mapper;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.model.Usuario;
import br.com.allypay.service.S3Service;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class UsuarioResumoMapper {

    private final S3Service s3Service;

    @Value("${app.aws.foto.url-validade-minutos:60}")
    private long urlValidadeMinutos;

    public UsuarioResumoResponse toResumo(Usuario usuario) {
        if (usuario == null) {
            return null;
        }

        String fotoUrl = null;
        if (usuario.getFotoChave() != null && s3Service.estaConfigurado()) {
            fotoUrl = s3Service.gerarUrlLeitura(
                    usuario.getFotoChave(), Duration.ofMinutes(urlValidadeMinutos));
        }

        return new UsuarioResumoResponse(usuario.getId(), usuario.getNome(), fotoUrl);
    }
}
