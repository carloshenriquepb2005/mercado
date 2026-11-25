package br.com.mercado.precificacao.core.exception;

public class AcessoNegadoException extends RuntimeException {
    public AcessoNegadoException() {
        super("Somente administradores podem cadastrar usuários.");
    }
}
