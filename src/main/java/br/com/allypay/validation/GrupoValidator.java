package br.com.allypay.validation;

import br.com.allypay.exception.AcessoNegadoException;
import br.com.allypay.exception.RecursoNaoEncontradoException;
import br.com.allypay.exception.RegraNegocioException;
import br.com.allypay.model.Grupo;
import br.com.allypay.model.Usuario;
import br.com.allypay.repository.GrupoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GrupoValidator {

    private final GrupoRepository grupoRepository;

    public Grupo buscarGrupo(Long grupoId) {
        return grupoRepository.findById(grupoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException("Grupo não encontrado."));
    }

    public Grupo validarParticipante(Long grupoId, Usuario usuario) {

        Grupo grupo = buscarGrupo(grupoId);

        boolean pertence = grupo.getParticipantes()
                .stream()
                .anyMatch(u -> u.getId().equals(usuario.getId()));

        if (!pertence) {
            throw new AcessoNegadoException("Você não faz parte deste grupo.");
        }

        return grupo;
    }

    public void validarUsuarioNaoPertence(Grupo grupo, Usuario usuario) {

        boolean pertence = grupo.getParticipantes()
                .stream()
                .anyMatch(u -> u.getId().equals(usuario.getId()));

        if (pertence) {
            throw new RegraNegocioException("Usuário já pertence ao grupo.");
        }
    }

}