package br.com.mercado.precificacao.port.output;

import java.util.List;

public interface BuscarProdutoSimilarOutputPort {
    /** Códigos principais distintos ligados ao código similar (vazio se não houver). */
    List<String> buscarCodigosPrincipais(String codigoSimilar);
}
