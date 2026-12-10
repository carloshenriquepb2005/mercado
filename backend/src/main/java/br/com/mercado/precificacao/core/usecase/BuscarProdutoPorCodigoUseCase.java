package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.CodigoBarrasInvalidoException;
import br.com.mercado.precificacao.core.exception.ProdutoAmbiguoException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.port.input.BuscarProdutoPorCodigoInputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoSimilarOutputPort;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Resolve o código lido: primeiro como código principal; se nenhum produto tiver esse código, pelos produtos
 * similares. Linhas repetidas que levam ao mesmo produto são ignoradas. Se o código levar a produtos
 * diferentes, a busca devolve os candidatos para o usuário escolher (o cadastro precisa de correção no
 * sistema principal).
 */
public final class BuscarProdutoPorCodigoUseCase implements BuscarProdutoPorCodigoInputPort {
    private static final Comparator<Produto> ORDEM_CANDIDATOS = Comparator
            .comparing((Produto produto) -> produto.getDescricao() == null ? "" : produto.getDescricao())
            .thenComparing(Produto::getId);

    private final BuscarProdutoOutputPort buscarProdutoOutputPort;
    private final BuscarProdutoSimilarOutputPort buscarProdutoSimilarOutputPort;

    public BuscarProdutoPorCodigoUseCase(BuscarProdutoOutputPort buscarProdutoOutputPort,
                                         BuscarProdutoSimilarOutputPort buscarProdutoSimilarOutputPort) {
        this.buscarProdutoOutputPort = buscarProdutoOutputPort;
        this.buscarProdutoSimilarOutputPort = buscarProdutoSimilarOutputPort;
    }

    @Override
    public Produto executar(String codigoBarras, Long produtoId) {
        String codigoNormalizado = normalizar(codigoBarras);
        List<Produto> candidatos = candidatos(codigoNormalizado);

        if (produtoId != null) {
            return candidatos.stream()
                    .filter(produto -> produtoId.equals(produto.getId()))
                    .findFirst()
                    .orElseThrow(ProdutoNaoEncontradoException::new);
        }
        if (candidatos.isEmpty()) {
            throw new ProdutoNaoEncontradoException();
        }
        if (candidatos.size() > 1) {
            throw new ProdutoAmbiguoException(candidatos);
        }
        return candidatos.get(0);
    }

    private List<Produto> candidatos(String codigo) {
        List<Produto> principais = buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of(codigo));
        if (!principais.isEmpty()) {
            return semRepetidos(principais);
        }
        List<String> codigosPrincipais = buscarProdutoSimilarOutputPort.buscarCodigosPrincipais(codigo);
        if (codigosPrincipais.isEmpty()) {
            return List.of();
        }
        return semRepetidos(buscarProdutoOutputPort.buscarPorCodigosPrincipais(codigosPrincipais));
    }

    private static List<Produto> semRepetidos(List<Produto> produtos) {
        Map<Long, Produto> porId = new LinkedHashMap<>();
        produtos.forEach(produto -> porId.putIfAbsent(produto.getId(), produto));
        return porId.values().stream().sorted(ORDEM_CANDIDATOS).toList();
    }

    private static String normalizar(String codigoBarras) {
        if (codigoBarras == null) {
            throw new CodigoBarrasInvalidoException();
        }
        String normalizado = codigoBarras.trim();
        if (normalizado.isEmpty() || normalizado.length() > 13 || !normalizado.matches("\\d+")) {
            throw new CodigoBarrasInvalidoException();
        }
        return normalizado;
    }
}
