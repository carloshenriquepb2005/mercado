package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.DataVencimentoInvalidaException;
import br.com.mercado.precificacao.core.exception.EstoqueLimiteExcedidoException;
import br.com.mercado.precificacao.core.exception.PrecoInvalidoException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.exception.QuantidadeInvalidaException;
import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.EntradaEstoque;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.NovaEntradaEstoque;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.core.service.ProdutoService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarEntradaEstoqueOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarLogAlteracaoOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RegistrarEntradaEstoqueUseCaseTest {
    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 5);
    private static final LocalDateTime AGORA = HOJE.atTime(23, 30);

    private AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private BuscarProdutoOutputPort buscarProdutoOutputPort;
    private RegistrarEntradaEstoqueOutputPort registrarEntradaOutputPort;
    private RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort;
    private RegistrarEntradaEstoqueUseCase useCase;

    @BeforeEach
    void setUp() {
        autenticarUsuarioInputPort = mock(AutenticarUsuarioInputPort.class);
        buscarProdutoOutputPort = mock(BuscarProdutoOutputPort.class);
        registrarEntradaOutputPort = mock(RegistrarEntradaEstoqueOutputPort.class);
        registrarLogAlteracaoOutputPort = mock(RegistrarLogAlteracaoOutputPort.class);
        Clock clock = Clock.fixed(AGORA.atZone(ZONA).toInstant(), ZONA);
        useCase = new RegistrarEntradaEstoqueUseCase(autenticarUsuarioInputPort, buscarProdutoOutputPort,
                registrarEntradaOutputPort, registrarLogAlteracaoOutputPort, new TransacaoDireta(),
                new ProdutoService(), new LogAlteracaoService(), clock);
        when(autenticarUsuarioInputPort.executar("Maria", "1234")).thenReturn(new Usuario(7L, "MARIA", 2));
    }

    @Test
    void deveRegistrarEntradaERetornarValoresAnterioresEAtuais() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("18.500", "6.90")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("31.000", "7.35")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        EntradaEstoque entrada = executar(new BigDecimal("12.5"), new BigDecimal("7.35"), null);

        // Assert
        assertThat(entrada.produtoId()).isEqualTo(15L);
        assertThat(entrada.estoqueAnterior()).isEqualByComparingTo("18.500");
        assertThat(entrada.estoqueAtual()).isEqualByComparingTo("31.000");
        assertThat(entrada.precoCustoAnterior()).isEqualByComparingTo("6.90");
        assertThat(entrada.precoCustoAtual()).isEqualByComparingTo("7.35");
    }

    @Test
    void deveRegistrarLogsDeEstoqueCustoEVencimentoNaMesmaOperacao() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("18.500", "6.90")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("31.000", "7.35")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        executar(new BigDecimal("12.5"), new BigDecimal("7.35"), LocalDate.of(2027, 3, 15));

        // Assert
        List<LogAlteracao> logs = logsRegistrados();
        assertThat(logs).extracting(LogAlteracao::campo)
                .containsExactly("ESTOQUE_ATUAL", "PRECO_CUSTO", "DATA_VENCIMENTO");
        assertThat(logs).extracting(LogAlteracao::acao).containsOnly(AcaoLog.ENTRADA_ESTOQUE_APP);
        assertThat(logs).extracting(LogAlteracao::usuario).containsOnly("MARIA");
        assertThat(logs).extracting(LogAlteracao::dataHora).containsOnly(AGORA);
        assertThat(logs).extracting(LogAlteracao::valorAntigo).containsExactly("18.500", "6.90", null);
        assertThat(logs).extracting(LogAlteracao::valorNovo).containsExactly("31.000", "7.35", "2027-03-15");
    }

    @Test
    void deveRegistrarSomenteEstoqueQuandoCustoENaoHaVencimento() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("1.000", "7.35")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("2.000", "7.35")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        executar(BigDecimal.ONE, new BigDecimal("7.35"), null);

        // Assert
        assertThat(logsRegistrados()).extracting(LogAlteracao::campo).containsExactly("ESTOQUE_ATUAL");
    }

    @Test
    void deveEnviarAoPortValoresNormalizadosDataAtualEMaximoDeEstoque() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("1.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("13.500", "7.30")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        executar(new BigDecimal("12.5"), new BigDecimal("7.3"), null);

        // Assert
        ArgumentCaptor<NovaEntradaEstoque> captor = ArgumentCaptor.forClass(NovaEntradaEstoque.class);
        verify(registrarEntradaOutputPort).registrarEntrada(eq(15L), captor.capture());
        NovaEntradaEstoque enviado = captor.getValue();
        assertThat(enviado.quantidade()).isEqualTo(new BigDecimal("12.500"));
        assertThat(enviado.precoCusto()).isEqualTo(new BigDecimal("7.30"));
        assertThat(enviado.dataAtualizacao()).isEqualTo(HOJE);
        assertThat(enviado.dataVencimento()).isNull();
        assertThat(enviado.limiteEstoque()).isEqualByComparingTo("9999999.999");
    }

    @Test
    void deveEnviarDataDeVencimentoQuandoInformada() {
        // Arrange
        LocalDate vencimento = LocalDate.of(2027, 3, 15);
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("1.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("2.000", "1.00")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        executar(BigDecimal.ONE, BigDecimal.ONE, vencimento);

        // Assert
        ArgumentCaptor<NovaEntradaEstoque> captor = ArgumentCaptor.forClass(NovaEntradaEstoque.class);
        verify(registrarEntradaOutputPort).registrarEntrada(eq(15L), captor.capture());
        assertThat(captor.getValue().dataVencimento()).isEqualTo(vencimento);
    }

    @Test
    void deveTratarEstoqueAnteriorNuloComoZeroEManterCustoAnteriorNulo() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto(null, null)));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("5.000", "7.00")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        EntradaEstoque entrada = executar(new BigDecimal("5"), new BigDecimal("7"), null);

        // Assert
        assertThat(entrada.estoqueAnterior()).isEqualByComparingTo("0");
        assertThat(entrada.estoqueAtual()).isEqualByComparingTo("5.000");
        assertThat(entrada.precoCustoAnterior()).isNull();
        assertThat(entrada.precoCustoAtual()).isEqualByComparingTo("7.00");
        List<LogAlteracao> logs = logsRegistrados();
        assertThat(logs).extracting(LogAlteracao::valorAntigo).containsExactly("0.000", null);
        assertThat(logs).extracting(LogAlteracao::valorNovo).containsExactly("5.000", "7.00");
    }

    @Test
    void deveRetornarEstoqueRealLidoAposAtualizacao() {
        // Arrange: uma venda concorrente reduziu o estoque entre a leitura inicial e a final
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("10.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("18.000", "2.00")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        EntradaEstoque entrada = executar(new BigDecimal("10"), new BigDecimal("2"), null);

        // Assert
        assertThat(entrada.estoqueAtual()).isEqualByComparingTo("18.000");
    }

    @Test
    void naoDeveFazerNadaQuandoCredenciaisForemInvalidas() {
        // Arrange
        when(autenticarUsuarioInputPort.executar("Maria", "errada")).thenThrow(new CredenciaisInvalidasException());

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("Maria", "errada", 15L, BigDecimal.ONE, BigDecimal.ONE, null))
                .isInstanceOf(CredenciaisInvalidasException.class);
        verifyNoInteractions(buscarProdutoOutputPort, registrarEntradaOutputPort, registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveRejeitarIdInvalidoSemConsultarNemGravar() {
        // Act / Assert
        assertThatThrownBy(() -> executarComId(0L, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> executarComId(null, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(buscarProdutoOutputPort, registrarEntradaOutputPort, registrarLogAlteracaoOutputPort);
    }

    @Test
    void naoDeveGravarQuandoQuantidadeInvalida() {
        // Act / Assert
        for (BigDecimal quantidade : new BigDecimal[]{null, BigDecimal.ZERO, new BigDecimal("-1"),
                new BigDecimal("1.0001"), new BigDecimal("10000000")}) {
            assertThatThrownBy(() -> executar(quantidade, BigDecimal.ONE, null))
                    .isInstanceOf(QuantidadeInvalidaException.class);
        }
        verifyNoInteractions(registrarEntradaOutputPort, registrarLogAlteracaoOutputPort);
    }

    @Test
    void naoDeveGravarQuandoVencimentoForAnteriorAHoje() {
        // Act / Assert
        assertThatThrownBy(() -> executar(BigDecimal.ONE, BigDecimal.ONE, HOJE.minusDays(1)))
                .isInstanceOf(DataVencimentoInvalidaException.class)
                .hasMessage("A data de vencimento não pode ser anterior à data atual.");
        verifyNoInteractions(buscarProdutoOutputPort, registrarEntradaOutputPort, registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveAceitarVencimentoHojeNoFusoDeSaoPaulo() {
        // Arrange: 23:30 em São Paulo já é o dia seguinte em UTC; "hoje" deve seguir o fuso local.
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("1.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("2.000", "1.00")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act
        executar(BigDecimal.ONE, BigDecimal.ONE, HOJE);

        // Assert
        ArgumentCaptor<NovaEntradaEstoque> captor = ArgumentCaptor.forClass(NovaEntradaEstoque.class);
        verify(registrarEntradaOutputPort).registrarEntrada(eq(15L), captor.capture());
        assertThat(captor.getValue().dataVencimento()).isEqualTo(HOJE);
    }

    @Test
    void naoDeveGravarQuandoCustoInvalido() {
        // Act / Assert
        for (BigDecimal custo : new BigDecimal[]{null, BigDecimal.ZERO, new BigDecimal("-1"),
                new BigDecimal("1.001"), new BigDecimal("100000000")}) {
            assertThatThrownBy(() -> executar(BigDecimal.ONE, custo, null))
                    .isInstanceOf(PrecoInvalidoException.class);
        }
        verifyNoInteractions(registrarEntradaOutputPort, registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveLancarNaoEncontradoQuandoProdutoNaoExiste() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(99L)).thenReturn(Optional.empty());

        // Act / Assert
        assertThatThrownBy(() -> executarComId(99L, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(ProdutoNaoEncontradoException.class);
        verify(registrarEntradaOutputPort, never()).registrarEntrada(any(), any());
        verifyNoInteractions(registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveLancarNaoEncontradoQuandoUpdateNaoAlteraLinhaEProdutoSumiu() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("1.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.empty());
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(false);

        // Act / Assert
        assertThatThrownBy(() -> executar(BigDecimal.ONE, BigDecimal.ONE, null))
                .isInstanceOf(ProdutoNaoEncontradoException.class);
        verifyNoInteractions(registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveLancarNaoEncontradoQuandoProdutoSomeEntreAtualizacaoELeituraFinal() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("1.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.empty());
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);

        // Act / Assert
        assertThatThrownBy(() -> executar(BigDecimal.ONE, BigDecimal.ONE, null))
                .isInstanceOf(ProdutoNaoEncontradoException.class);
        verifyNoInteractions(registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveLancarLimiteExcedidoQuandoUpdateNaoAlteraLinhaEProdutoExiste() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L))
                .thenReturn(Optional.of(produto("9999999.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("9999999.000", "1.00")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(false);

        // Act / Assert
        assertThatThrownBy(() -> executar(new BigDecimal("5"), BigDecimal.ONE, null))
                .isInstanceOf(EstoqueLimiteExcedidoException.class);
        verifyNoInteractions(registrarLogAlteracaoOutputPort);
    }

    @Test
    void devePropagarFalhaAoGravarLogParaDesfazerATransacao() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("1.000", "1.00")));
        when(buscarProdutoOutputPort.buscarPorId(15L)).thenReturn(Optional.of(produto("2.000", "1.00")));
        when(registrarEntradaOutputPort.registrarEntrada(eq(15L), any())).thenReturn(true);
        doThrow(new IllegalStateException("falha no log")).when(registrarLogAlteracaoOutputPort).registrar(any());

        // Act / Assert
        assertThatThrownBy(() -> executar(BigDecimal.ONE, BigDecimal.ONE, null))
                .isInstanceOf(IllegalStateException.class);
    }

    private EntradaEstoque executar(BigDecimal quantidade, BigDecimal precoCusto, LocalDate dataVencimento) {
        return useCase.executar("Maria", "1234", 15L, quantidade, precoCusto, dataVencimento);
    }

    private EntradaEstoque executarComId(Long id, BigDecimal quantidade, BigDecimal precoCusto) {
        return useCase.executar("Maria", "1234", id, quantidade, precoCusto, null);
    }

    @SuppressWarnings("unchecked")
    private List<LogAlteracao> logsRegistrados() {
        ArgumentCaptor<List<LogAlteracao>> captor = ArgumentCaptor.forClass(List.class);
        verify(registrarLogAlteracaoOutputPort).registrar(captor.capture());
        return captor.getValue();
    }

    private static Produto produto(String estoque, String custo) {
        return new Produto(15L, "123", "Produto", "UN", new BigDecimal("9.50"),
                custo == null ? null : new BigDecimal(custo), "12345678",
                estoque == null ? null : new BigDecimal(estoque));
    }
}
