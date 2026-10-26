package br.com.allypay.service;

import br.com.allypay.exception.RegraNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("UsuarioService - guarda de dimensões da foto (anti decompression bomb)")
class UsuarioServiceTest {

    // validarDimensoes não usa nenhuma dependência, então dá para construir o service com nulls.
    private final UsuarioService service = new UsuarioService(null, null, null, null, null);

    private byte[] png(int largura, int altura) throws IOException {
        BufferedImage img = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    @Test
    @DisplayName("imagem dentro do teto passa")
    void dentroDoTeto_passa() throws IOException {
        byte[] img = png(50, 50); // 2.500 pixels
        assertDoesNotThrow(() -> service.validarDimensoes(img, 10_000L));
    }

    @Test
    @DisplayName("imagem acima do teto é rejeitada (é o caso da bomba: dimensões gigantes)")
    void acimaDoTeto_rejeitada() throws IOException {
        byte[] img = png(50, 50); // 2.500 pixels, mas o teto do teste é 1.000
        assertThrows(RegraNegocioException.class, () -> service.validarDimensoes(img, 1_000L));
    }

    @Test
    @DisplayName("arquivo que não é imagem de verdade é rejeitado")
    void naoEhImagem_rejeitada() {
        byte[] lixo = "isto nao e uma imagem".getBytes(StandardCharsets.UTF_8);
        assertThrows(RegraNegocioException.class, () -> service.validarDimensoes(lixo, 999_999L));
    }
}
