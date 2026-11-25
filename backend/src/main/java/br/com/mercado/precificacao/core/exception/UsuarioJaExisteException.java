package br.com.mercado.precificacao.core.exception;

public class UsuarioJaExisteException extends RuntimeException {
    public UsuarioJaExisteException() {
        super("Já existe um usuário com este nome.");
    }
}
