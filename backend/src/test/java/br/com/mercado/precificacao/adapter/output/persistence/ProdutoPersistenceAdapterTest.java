package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.entity.ProdutoJpaEntity;
import br.com.mercado.precificacao.adapter.output.persistence.mapper.ProdutoPersistenceMapper;
import br.com.mercado.precificacao.adapter.output.persistence.repository.ProdutoJpaRepository;
import br.com.mercado.precificacao.adapter.output.persistence.repository.ProdutoSimilarJpaRepository;
import br.com.mercado.precificacao.core.model.NovaEntradaEstoque;
import br.com.mercado.precificacao.util.CapturaLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProdutoPersistenceAdapterTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 5);
    private static final BigDecimal LIMITE = new BigDecimal("9999999.999");

    private ProdutoJpaRepository produtoRepository;
    private ProdutoSimilarJpaRepository similarRepository;
    private ProdutoPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        produtoRepository = mock(ProdutoJpaRepository.class);
        similarRepository = mock(ProdutoSimilarJpaRepository.class);
        adapter = new ProdutoPersistenceAdapter(produtoRepository, similarRepository,
                new ProdutoPersistenceMapper());
    }

    @Test
    void deveBuscarPrincipalEPorId() {
        ProdutoJpaEntity entity = entity();
        when(produtoRepository.findAllByCodigoProdutoIn(List.of("123"))).thenReturn(List.of(entity));
        when(produtoRepository.findById(1)).thenReturn(Optional.of(entity));
        assertThat(adapter.buscarPorCodigosPrincipais(List.of("123"))).singleElement()
                .extracting("descricao").isEqualTo("Produto");
        assertThat(adapter.buscarPorId(1L)).get().extracting("id").isEqualTo(1L);
    }

    @Test
    void deveDevolverListaVaziaSemConsultarQuandoNaoHaCodigos() {
        assertThat(adapter.buscarPorCodigosPrincipais(List.of())).isEmpty();
        verify(produtoRepository, never()).findAllByCodigoProdutoIn(any());
    }

    @Test
    void deveTratarIdForaDoIntDoLegadoComoProdutoInexistente() {
        // O ID de produtos é int no legado: um ID maior não pode virar erro 500.
        long foraDoInt = Integer.MAX_VALUE + 1L;

        assertThat(adapter.buscarPorId(foraDoInt)).isEmpty();
        assertThat(adapter.buscarPorIdBloqueando(foraDoInt)).isEmpty();
        assertThat(adapter.atualizarPreco(foraDoInt, BigDecimal.TEN)).isFalse();
        assertThat(adapter.registrarEntrada(foraDoInt, entrada(null))).isFalse();
        verify(produtoRepository, never()).registrarEntradaEstoque(any(), any(), any(), any(), any());
        verify(produtoRepository, never()).findById(any());
        verify(produtoRepository, never()).buscarPorIdBloqueando(any());
        verify(produtoRepository, never()).atualizarPrecoPorId(any(), any());
    }

    @Test
    void deveBuscarPorIdBloqueandoALinha() {
        // Arrange
        when(produtoRepository.buscarPorIdBloqueando(1)).thenReturn(Optional.of(entity()));
        when(produtoRepository.buscarPorIdBloqueando(2)).thenReturn(Optional.empty());

        // Act / Assert
        assertThat(adapter.buscarPorIdBloqueando(1L)).get().extracting("id").isEqualTo(1L);
        assertThat(adapter.buscarPorIdBloqueando(2L)).isEmpty();
        verify(produtoRepository, never()).findById(any());
    }

    @Test
    void deveBuscarSimilar() {
        when(similarRepository.buscarCodigosPrincipais("999")).thenReturn(List.of("123", "456"));
        assertThat(adapter.buscarCodigosPrincipais("999")).containsExactly("123", "456");
    }

    @Test
    void deveInformarSeAlgumaLinhaFoiAtualizada() {
        when(produtoRepository.atualizarPrecoPorId(1, new BigDecimal("10.00"))).thenReturn(1);
        assertThat(adapter.atualizarPreco(1L, new BigDecimal("10.00"))).isTrue();

        when(produtoRepository.atualizarPrecoPorId(2, new BigDecimal("10.00"))).thenReturn(0);
        assertThat(adapter.atualizarPreco(2L, new BigDecimal("10.00"))).isFalse();
    }

    @Test
    void deveMapearPrecoDeCustoIncluindoNulo() {
        ProdutoJpaEntity comCusto = entity();
        ProdutoJpaEntity semCusto = new ProdutoJpaEntity(2, "456", "Outro", null, null, null, null, null);
        when(produtoRepository.findById(1)).thenReturn(Optional.of(comCusto));
        when(produtoRepository.findById(2)).thenReturn(Optional.of(semCusto));

        assertThat(adapter.buscarPorId(1L)).get().extracting("precoCusto").isEqualTo(new BigDecimal("6.90"));
        assertThat(adapter.buscarPorId(2L)).get().extracting("precoCusto").isNull();
    }

    @Test
    void deveUsarQuerySemVencimentoQuandoDataNaoInformada() {
        // Arrange
        NovaEntradaEstoque entrada = entrada(null);
        when(produtoRepository.registrarEntradaEstoque(1, new BigDecimal("2.500"), new BigDecimal("7.35"),
                HOJE, LIMITE)).thenReturn(1);

        // Act
        boolean registrada = adapter.registrarEntrada(1L, entrada);

        // Assert
        assertThat(registrada).isTrue();
        verify(produtoRepository).registrarEntradaEstoque(1, new BigDecimal("2.500"), new BigDecimal("7.35"),
                HOJE, LIMITE);
        verify(produtoRepository, never()).registrarEntradaEstoqueComVencimento(
                any(), any(), any(), any(), any(), any());
    }

    @Test
    void deveUsarQueryComVencimentoQuandoDataInformada() {
        // Arrange
        LocalDate vencimento = LocalDate.of(2027, 3, 15);
        when(produtoRepository.registrarEntradaEstoqueComVencimento(1, new BigDecimal("2.500"),
                new BigDecimal("7.35"), HOJE, vencimento, LIMITE)).thenReturn(1);

        // Act
        boolean registrada = adapter.registrarEntrada(1L, entrada(vencimento));

        // Assert
        assertThat(registrada).isTrue();
        verify(produtoRepository, never()).registrarEntradaEstoque(any(), any(), any(), any(), any());
    }

    @Test
    void deveInformarFalsoQuandoNenhumaLinhaForAlteradaNaEntrada() {
        when(produtoRepository.registrarEntradaEstoque(any(), any(), any(), any(), any())).thenReturn(0);
        when(produtoRepository.registrarEntradaEstoqueComVencimento(any(), any(), any(), any(), any(), any()))
                .thenReturn(0);

        assertThat(adapter.registrarEntrada(1L, entrada(null))).isFalse();
        assertThat(adapter.registrarEntrada(1L, entrada(LocalDate.of(2027, 3, 15)))).isFalse();
    }

    @Test
    void deveRegistrarNoLogOIdDoProdutoENuncaOsValores() {
        // Arrange
        when(produtoRepository.atualizarPrecoPorId(1, new BigDecimal("10.55"))).thenReturn(1);
        when(produtoRepository.registrarEntradaEstoque(1, new BigDecimal("2.500"), new BigDecimal("7.35"),
                HOJE, LIMITE)).thenReturn(1);
        when(produtoRepository.registrarEntradaEstoqueComVencimento(1, new BigDecimal("2.500"),
                new BigDecimal("7.35"), HOJE, LocalDate.of(2027, 3, 15), LIMITE)).thenReturn(1);

        try (CapturaLog captura = CapturaLog.de(ProdutoPersistenceAdapter.class)) {
            // Act
            adapter.atualizarPreco(1L, new BigDecimal("10.55"));
            adapter.registrarEntrada(1L, entrada(null));
            adapter.registrarEntrada(1L, entrada(LocalDate.of(2027, 3, 15)));

            // Assert
            assertThat(captura.texto()).contains("Preço atualizado para o produto id=1",
                    "Tentativa de entrada no estoque para o produto id=1 comVencimento=false",
                    "Tentativa de entrada no estoque para o produto id=1 comVencimento=true",
                    "Entrada no estoque registrada para o produto id=1");
            assertThat(captura.texto()).doesNotContain("10.55", "2.500", "7.35", "2027");
        }
    }

    @Test
    void deveAvisarNoLogQuandoNenhumaLinhaForAfetada() {
        when(produtoRepository.atualizarPrecoPorId(2, new BigDecimal("10.00"))).thenReturn(0);
        when(produtoRepository.registrarEntradaEstoque(any(), any(), any(), any(), any())).thenReturn(0);

        try (CapturaLog captura = CapturaLog.de(ProdutoPersistenceAdapter.class)) {
            adapter.atualizarPreco(2L, new BigDecimal("10.00"));
            adapter.registrarEntrada(2L, entrada(null));

            assertThat(captura.eventos()).filteredOn(evento -> evento.getLevel().toString().equals("WARN"))
                    .extracting(evento -> evento.getFormattedMessage())
                    .containsExactly("Preço não atualizado: nenhuma linha afetada para o produto id=2",
                            "Entrada no estoque não aplicada ao produto id=2: nenhuma linha afetada "
                                    + "(produto inexistente ou limite de estoque)");
        }
    }

    private static NovaEntradaEstoque entrada(LocalDate vencimento) {
        return new NovaEntradaEstoque(new BigDecimal("2.500"), new BigDecimal("7.35"), HOJE, vencimento, LIMITE);
    }

    private static ProdutoJpaEntity entity() {
        return new ProdutoJpaEntity(1, "123", "Produto", "UN",
                new BigDecimal("9.50"), new BigDecimal("6.90"), "12345678", new BigDecimal("7.000"));
    }
}

