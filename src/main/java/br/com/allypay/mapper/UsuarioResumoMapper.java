package br.com.allypay.mapper;

import br.com.allypay.dto.usuario.UsuarioResumoResponse;
import br.com.allypay.model.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UsuarioResumoMapper {

    private final FotoPerfilResolver fotoPerfilResolver;

    public UsuarioResumoResponse toResumo(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return new UsuarioResumoResponse(
                usuario.getId(), usuario.getNome(), fotoPerfilResolver.urlDaFoto(usuario), usuario.isAtivo());
    }
}
