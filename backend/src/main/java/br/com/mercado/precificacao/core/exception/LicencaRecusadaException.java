package br.com.mercado.precificacao.core.exception;

/** O servidor de licenças recusou o pedido (ex.: CNPJ ou máquina que já usaram o teste). */
public class LicencaRecusadaException extends RuntimeException {
    public LicencaRecusadaException(String message) {
        super(message);
    }
}
