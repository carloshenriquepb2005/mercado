package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.ProdutoJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProdutoJpaRepository extends JpaRepository<ProdutoJpaEntity, Integer> {
    /** CODIGO_PRODUTO não tem índice único no legado: a busca devolve todas as linhas encontradas. */
    List<ProdutoJpaEntity> findAllByCodigoProdutoIn(Collection<String> codigosProduto);

    /** SELECT ... FOR UPDATE: segura a linha até o fim da transação, para o log registrar o valor antigo correto. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProdutoJpaEntity p where p.id = :id")
    Optional<ProdutoJpaEntity> buscarPorIdBloqueando(@Param("id") Integer id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ProdutoJpaEntity p
               set p.precoUnitario = :novoPreco
             where p.id = :id
            """)
    int atualizarPrecoPorId(@Param("id") Integer id, @Param("novoPreco") BigDecimal novoPreco);

    /**
     * Entrada no estoque sem data de vencimento: a coluna DATA_VENCIMENTO não participa do UPDATE.
     * Consultas nativas evitam mapear DATA_ATUALIZACAO/DATA_VENCIMENTO (somente escrita) na entidade.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE produtos
               SET ESTOQUE_ATUAL = COALESCE(ESTOQUE_ATUAL, 0) + :quantidade,
                   PRECO_CUSTO = :precoCusto,
                   DATA_ATUALIZACAO = :dataAtualizacao
             WHERE ID = :id
               AND COALESCE(ESTOQUE_ATUAL, 0) + :quantidade <= :limiteEstoque
            """, nativeQuery = true)
    int registrarEntradaEstoque(@Param("id") Integer id,
                                @Param("quantidade") BigDecimal quantidade,
                                @Param("precoCusto") BigDecimal precoCusto,
                                @Param("dataAtualizacao") LocalDate dataAtualizacao,
                                @Param("limiteEstoque") BigDecimal limiteEstoque);

    /** Entrada no estoque com data de vencimento informada pelo usuário. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE produtos
               SET ESTOQUE_ATUAL = COALESCE(ESTOQUE_ATUAL, 0) + :quantidade,
                   PRECO_CUSTO = :precoCusto,
                   DATA_ATUALIZACAO = :dataAtualizacao,
                   DATA_VENCIMENTO = :dataVencimento
             WHERE ID = :id
               AND COALESCE(ESTOQUE_ATUAL, 0) + :quantidade <= :limiteEstoque
            """, nativeQuery = true)
    int registrarEntradaEstoqueComVencimento(@Param("id") Integer id,
                                             @Param("quantidade") BigDecimal quantidade,
                                             @Param("precoCusto") BigDecimal precoCusto,
                                             @Param("dataAtualizacao") LocalDate dataAtualizacao,
                                             @Param("dataVencimento") LocalDate dataVencimento,
                                             @Param("limiteEstoque") BigDecimal limiteEstoque);
}
