package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.StatusLicenca;

public interface ConsultarStatusLicencaInputPort {
    StatusLicenca executar();
}
