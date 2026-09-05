package br.com.allypay.service;

import br.com.allypay.repository.CodigoRecuperacaoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TentativaRecuperacaoService {

    private final CodigoRecuperacaoRepository codigoRepository;

    /**
     * Incrementa o contador de tentativas numa transação SEPARADA (REQUIRES_NEW).
     * Assim ele persiste mesmo quando o fluxo de redefinição lança erro logo em seguida
     * e faz rollback da transação principal.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarFalha(Long codigoId) {
        codigoRepository.incrementarTentativas(codigoId);
    }
}
