package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.mapper.ProdutoPersistenceMapper;
import br.com.mercado.precificacao.adapter.output.persistence.repository.ProdutoJpaRepository;
import br.com.mercado.precificacao.adapter.output.persistence.repository.ProdutoSimilarJpaRepository;
import br.com.mercado.precificacao.core.model.NovaEntradaEstoque;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.port.output.AtualizarPrecoProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoSimilarOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarEntradaEstoqueOutputPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Component
public class ProdutoPersistenceAdapter
        implements BuscarProdutoOutputPort, BuscarProdutoSimilarOutputPort, AtualizarPrecoProdutoOutputPort,
        RegistrarEntradaEstoqueOutputPort {
    private static final Logger log = LoggerFactory.getLogger(ProdutoPersistenceAdapter.class);

    private final ProdutoJpaRepository produtoRepository;
    private final ProdutoSimilarJpaRepository similarRepository;
    private final ProdutoPersistenceMapper mapper;

    public ProdutoPersistenceAdapter(ProdutoJpaRepository produtoRepository,
                                     ProdutoSimilarJpaRepository similarRepository,
                                     ProdutoPersistenceMapper mapper) {
        this.produtoRepository = produtoRepository;
        this.similarRepository = similarRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Produto> buscarPorCodigosPrincipais(Collection<String> codigosPrincipais) {
        if (codigosPrincipais.isEmpty()) {
            return List.of();
        }
        return produtoRepository.findAllByCodigoProdutoIn(codigosPrincipais).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Produto> buscarPorId(Long id) {
        return idLegado(id).flatMap(produtoRepository::findById).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public Optional<Produto> buscarPorIdBloqueando(Long id) {
        return idLegado(id).flatMap(produtoRepository::buscarPorIdBloqueando).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> buscarCodigosPrincipais(String codigoSimilar) {
        return similarRepository.buscarCodigosPrincipais(codigoSimilar);
    }

    @Override
    @Transactional
    public boolean atualizarPreco(Long produtoId, BigDecimal novoPreco) {
        Optional<Integer> id = idLegado(produtoId);
        if (id.isEmpty()) {
            return false;
        }
        log.info("Tentativa de atualização de preço para o produto id={}", produtoId);
        int linhasAtualizadas = produtoRepository.atualizarPrecoPorId(id.get(), novoPreco);
        if (linhasAtualizadas > 0) {
            log.info("Preço atualizado para o produto id={}", produtoId);
        } else {
            log.warn("Preço não atualizado: nenhuma linha afetada para o produto id={}", produtoId);
        }
        return linhasAtualizadas > 0;
    }

    @Override
    @Transactional
    public boolean registrarEntrada(Long produtoId, NovaEntradaEstoque entrada) {
        Optional<Integer> idLegado = idLegado(produtoId);
        if (idLegado.isEmpty()) {
            return false;
        }
        int id = idLegado.get();
        log.info("Tentativa de entrada no estoque para o produto id={} comVencimento={}", produtoId,
                entrada.dataVencimento() != null);
        int linhasAtualizadas = entrada.dataVencimento() == null
                ? produtoRepository.registrarEntradaEstoque(id, entrada.quantidade(), entrada.precoCusto(),
                        entrada.dataAtualizacao(), entrada.limiteEstoque())
                : produtoRepository.registrarEntradaEstoqueComVencimento(id, entrada.quantidade(),
                        entrada.precoCusto(), entrada.dataAtualizacao(), entrada.dataVencimento(),
                        entrada.limiteEstoque());
        if (linhasAtualizadas > 0) {
            log.info("Entrada no estoque registrada para o produto id={}", produtoId);
        } else {
            log.warn("Entrada no estoque não aplicada ao produto id={}: nenhuma linha afetada "
                    + "(produto inexistente ou limite de estoque)", produtoId);
        }
        return linhasAtualizadas > 0;
    }

    /** O ID de produtos é int no legado: um ID maior não existe (vira "produto não encontrado", e não erro 500). */
    private static Optional<Integer> idLegado(Long id) {
        return id == null || id <= 0 || id > Integer.MAX_VALUE ? Optional.empty() : Optional.of(id.intValue());
    }
}
