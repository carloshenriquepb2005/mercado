package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.StatusLicenca;

public interface AtivarTesteInputPort {
    StatusLicenca executar(String usernameAdministrador, String senhaAdministrador, String cnpj, String email);
}
