package br.com.mercado.precificacao.core.exception;

import br.com.mercado.precificacao.core.model.SituacaoLicenca;

public class LicencaInvalidaException extends RuntimeException {
    private final SituacaoLicenca situacao;

    public LicencaInvalidaException(SituacaoLicenca situacao, String message) {
        super(message);
        this.situacao = situacao;
    }

    public SituacaoLicenca getSituacao() {
        return situacao;
    }
}
