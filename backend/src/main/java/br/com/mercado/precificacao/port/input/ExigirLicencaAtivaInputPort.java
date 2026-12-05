package br.com.mercado.precificacao.port.input;

public interface ExigirLicencaAtivaInputPort {
    /** Lança LicencaInvalidaException quando a licença não está ativa. */
    void executar();
}
