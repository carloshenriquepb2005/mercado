package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.ProdutoSimilarId;
import br.com.mercado.precificacao.adapter.output.persistence.entity.ProdutoSimilarJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProdutoSimilarJpaRepository
        extends JpaRepository<ProdutoSimilarJpaEntity, ProdutoSimilarId> {
    /** O legado tem linhas repetidas e códigos similares ligados a mais de um produto: devolve todos, sem repetir. */
    @Query("""
            select distinct ps.id.codigoProduto
              from ProdutoSimilarJpaEntity ps
             where ps.id.codigoSimilar = :codigoSimilar
            """)
    List<String> buscarCodigosPrincipais(@Param("codigoSimilar") String codigoSimilar);
}
