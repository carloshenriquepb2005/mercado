package br.com.mercado.precificacao.core.exception;

import br.com.mercado.precificacao.core.model.Produto;

import java.util.List;

/** O código lido está ligado a mais de um produto no cadastro: o usuário escolhe um dos candidatos. */
public class ProdutoAmbiguoException extends RuntimeException {
    private final transient List<Produto> candidatos;

    public ProdutoAmbiguoException(List<Produto> candidatos) {
        super("Este código está ligado a mais de um produto. Escolha o produto correto.");
        this.candidatos = List.copyOf(candidatos);
    }

    public List<Produto> getCandidatos() {
        return candidatos;
    }
}
