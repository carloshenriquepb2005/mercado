package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.CodigoBarrasInvalidoException;
import br.com.mercado.precificacao.core.exception.ProdutoAmbiguoException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoSimilarOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BuscarProdutoPorCodigoUseCaseTest {
    private BuscarProdutoOutputPort buscarProdutoOutputPort;
    private BuscarProdutoSimilarOutputPort buscarProdutoSimilarOutputPort;
    private BuscarProdutoPorCodigoUseCase useCase;

    @BeforeEach
    void setUp() {
        buscarProdutoOutputPort = mock(BuscarProdutoOutputPort.class);
        buscarProdutoSimilarOutputPort = mock(BuscarProdutoSimilarOutputPort.class);
        useCase = new BuscarProdutoPorCodigoUseCase(
                buscarProdutoOutputPort, buscarProdutoSimilarOutputPort);
    }

    @Test
    void deveRetornarPrincipalSemConsultarSimilar() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("001234")))
                .thenReturn(List.of(produto(1L, "001234", "Produto")));

        // Act
        Produto result = useCase.executar(" 001234 ", null);

        // Assert
        assertThat(result.getCodigoBarras()).isEqualTo("001234");
        verify(buscarProdutoSimilarOutputPort, never()).buscarCodigosPrincipais(anyString());
    }

    @Test
    void deveResolverCodigoSimilar() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("999"))).thenReturn(List.of());
        when(buscarProdutoSimilarOutputPort.buscarCodigosPrincipais("999")).thenReturn(List.of("001234"));
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("001234")))
                .thenReturn(List.of(produto(1L, "001234", "Produto")));

        // Act
        Produto result = useCase.executar("999", null);

        // Assert
        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void deveIgnorarLinhasRepetidasQueLevamAoMesmoProduto() {
        // Arrange: o legado tem o mesmo produto repetido por mais de um caminho
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("999"))).thenReturn(List.of());
        when(buscarProdutoSimilarOutputPort.buscarCodigosPrincipais("999")).thenReturn(List.of("001234"));
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("001234")))
                .thenReturn(List.of(produto(1L, "001234", "Produto"), produto(1L, "001234", "Produto")));

        // Act
        Produto result = useCase.executar("999", null);

        // Assert
        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void deveDevolverOsCandidatosOrdenadosQuandoOSimilarLevaAProdutosDiferentes() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("999"))).thenReturn(List.of());
        when(buscarProdutoSimilarOutputPort.buscarCodigosPrincipais("999")).thenReturn(List.of("002", "001"));
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("002", "001")))
                .thenReturn(List.of(produto(2L, "002", "SUCO UVA"), produto(1L, "001", "SUCO LARANJA")));

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("999", null))
                .isInstanceOfSatisfying(ProdutoAmbiguoException.class, excecao ->
                        assertThat(excecao.getCandidatos()).extracting(Produto::getId).containsExactly(1L, 2L));
    }

    @Test
    void deveAbrirOProdutoEscolhidoEntreOsCandidatos() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("999"))).thenReturn(List.of());
        when(buscarProdutoSimilarOutputPort.buscarCodigosPrincipais("999")).thenReturn(List.of("001", "002"));
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("001", "002")))
                .thenReturn(List.of(produto(1L, "001", "SUCO LARANJA"), produto(2L, "002", "SUCO UVA")));

        // Act
        Produto result = useCase.executar("999", 2L);

        // Assert
        assertThat(result.getDescricao()).isEqualTo("SUCO UVA");
    }

    @Test
    void deveRecusarProdutoEscolhidoQueNaoEstaLigadoAoCodigo() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("001")))
                .thenReturn(List.of(produto(1L, "001", "SUCO LARANJA")));

        // Act / Assert: o ID escolhido não pode abrir um produto qualquer
        assertThatThrownBy(() -> useCase.executar("001", 50L))
                .isInstanceOf(ProdutoNaoEncontradoException.class);
    }

    @Test
    void deveFalharQuandoCodigoOuProdutoDoSimilarNaoExistir() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("999"))).thenReturn(List.of());
        when(buscarProdutoSimilarOutputPort.buscarCodigosPrincipais("999")).thenReturn(List.of());

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("999", null))
                .isInstanceOf(ProdutoNaoEncontradoException.class);

        // Arrange
        when(buscarProdutoSimilarOutputPort.buscarCodigosPrincipais("999")).thenReturn(List.of("001234"));
        when(buscarProdutoOutputPort.buscarPorCodigosPrincipais(List.of("001234"))).thenReturn(List.of());

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("999", null))
                .isInstanceOf(ProdutoNaoEncontradoException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "12A", "12345678901234"})
    void deveRejeitarCodigoInvalido(String codigo) {
        // Act / Assert
        assertThatThrownBy(() -> useCase.executar(codigo, null))
                .isInstanceOf(CodigoBarrasInvalidoException.class);
    }

    private static Produto produto(Long id, String codigo, String descricao) {
        return new Produto(id, codigo, descricao, "UN", new BigDecimal("9.50"), new BigDecimal("6.90"), "12345678",
                new BigDecimal("10.000"));
    }
}
