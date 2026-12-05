package br.com.mercado.precificacao.core.exception;

public class ServidorLicencaIndisponivelException extends RuntimeException {
    public ServidorLicencaIndisponivelException() {
        super("Não foi possível falar com o servidor de licenças. Verifique a internet do servidor.");
    }
}
