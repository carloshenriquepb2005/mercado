package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.Produto;

public interface BuscarProdutoPorCodigoInputPort {
    /**
     * Busca pelo código principal ou similar. {@code produtoId} é opcional: escolhe um dos produtos quando o
     * código está ligado a mais de um; nulo, a busca falha com a lista de candidatos se houver ambiguidade.
     */
    Produto executar(String codigoBarras, Long produtoId);
}
