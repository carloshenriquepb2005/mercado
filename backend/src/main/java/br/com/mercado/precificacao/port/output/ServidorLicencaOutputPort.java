package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.SolicitacaoTeste;

public interface ServidorLicencaOutputPort {
    /** Devolve o token assinado. Lança LicencaRecusadaException ou ServidorLicencaIndisponivelException. */
    String ativarTeste(SolicitacaoTeste solicitacao);

    /** Devolve o token assinado. Lança LicencaRecusadaException ou ServidorLicencaIndisponivelException. */
    String renovar(String fingerprintHash);
}
