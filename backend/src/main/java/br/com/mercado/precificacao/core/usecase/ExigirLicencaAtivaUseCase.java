package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import br.com.mercado.precificacao.port.input.ExigirLicencaAtivaInputPort;

public final class ExigirLicencaAtivaUseCase implements ExigirLicencaAtivaInputPort {
    private final ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort;

    public ExigirLicencaAtivaUseCase(ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort) {
        this.consultarStatusLicencaInputPort = consultarStatusLicencaInputPort;
    }

    @Override
    public void executar() {
        StatusLicenca status = consultarStatusLicencaInputPort.executar();
        if (!status.ativa()) {
            throw new LicencaInvalidaException(status.situacao(), status.mensagem());
        }
    }
}
