package br.com.mercado.precificacao.core.exception;

public class DataVencimentoInvalidaException extends RuntimeException {
    public DataVencimentoInvalidaException(String message) {
        super(message);
    }
}
