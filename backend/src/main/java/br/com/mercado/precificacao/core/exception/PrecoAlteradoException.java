package br.com.mercado.precificacao.core.exception;

/** O preço mudou desde que o usuário abriu o produto: nada é gravado e o app recarrega o preço atual. */
public class PrecoAlteradoException extends RuntimeException {
    public PrecoAlteradoException() {
        super("O preço deste produto foi alterado por outra pessoa enquanto você editava. "
                + "Confira o preço atual e salve novamente.");
    }
}
