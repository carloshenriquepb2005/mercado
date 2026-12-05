package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.LicencaArmazenada;

import java.util.Optional;

public interface ArmazenamentoLicencaOutputPort {
    Optional<LicencaArmazenada> ler();

    void salvar(LicencaArmazenada licenca);
}
