package br.com.mercado.precificacao.core.exception;

public class AcessoNegadoException extends RuntimeException {
    public AcessoNegadoException() {
        super("Somente administradores podem gerenciar usuários.");
    }

    public AcessoNegadoException(String message) {
        super(message);
    }
}
