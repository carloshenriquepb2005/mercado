package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.Produto;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BuscarProdutoOutputPort {
    /** Produtos cujo código principal está entre os informados (o código principal não é único no legado). */
    List<Produto> buscarPorCodigosPrincipais(Collection<String> codigosPrincipais);

    Optional<Produto> buscarPorId(Long id);

    /**
     * Lê o produto bloqueando a linha até o fim da transação em andamento (SELECT ... FOR UPDATE), para que
     * os valores antigos gravados no log não sejam alterados por uma operação concorrente.
     */
    Optional<Produto> buscarPorIdBloqueando(Long id);
}
