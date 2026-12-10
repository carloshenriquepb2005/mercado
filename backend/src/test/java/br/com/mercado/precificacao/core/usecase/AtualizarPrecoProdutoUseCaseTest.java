package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.PrecoAlteradoException;
import br.com.mercado.precificacao.core.exception.PrecoInvalidoException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.core.service.ProdutoService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.AtualizarPrecoProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarLogAlteracaoOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AtualizarPrecoProdutoUseCaseTest {
    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 30, 10, 15, 30);

    private AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private BuscarProdutoOutputPort buscarProdutoOutputPort;
    private AtualizarPrecoProdutoOutputPort atualizarPrecoProdutoOutputPort;
    private RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort;
    private AtualizarPrecoProdutoUseCase useCase;

    @BeforeEach
    void setUp() {
        autenticarUsuarioInputPort = mock(AutenticarUsuarioInputPort.class);
        buscarProdutoOutputPort = mock(BuscarProdutoOutputPort.class);
        atualizarPrecoProdutoOutputPort = mock(AtualizarPrecoProdutoOutputPort.class);
        registrarLogAlteracaoOutputPort = mock(RegistrarLogAlteracaoOutputPort.class);
        Clock clock = Clock.fixed(AGORA.atZone(ZONA).toInstant(), ZONA);
        useCase = new AtualizarPrecoProdutoUseCase(autenticarUsuarioInputPort, buscarProdutoOutputPort,
                atualizarPrecoProdutoOutputPort, registrarLogAlteracaoOutputPort, new TransacaoDireta(),
                new ProdutoService(), new LogAlteracaoService(), clock);
        when(autenticarUsuarioInputPort.executar("Maria", "1234")).thenReturn(new Usuario(7L, "MARIA", 2));
    }

    @Test
    void deveAtualizarComIdEPrecoCorretosERegistrarLog() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("9.50")));
        when(atualizarPrecoProdutoOutputPort.atualizarPreco(15L, new BigDecimal("10.50"))).thenReturn(true);

        // Act
        useCase.executar("Maria", "1234", 15L, new BigDecimal("10.5"), null);

        // Assert
        verify(atualizarPrecoProdutoOutputPort).atualizarPreco(15L, new BigDecimal("10.50"));
        List<LogAlteracao> logs = logsRegistrados();
        assertThat(logs).hasSize(1);
        LogAlteracao log = logs.get(0);
        assertThat(log.usuario()).isEqualTo("MARIA");
        assertThat(log.dataHora()).isEqualTo(AGORA);
        assertThat(log.acao()).isEqualTo(AcaoLog.ALTERACAO_PRECO_APP);
        assertThat(log.campo()).isEqualTo("PRECO_UNITARIO");
        assertThat(log.valorAntigo()).isEqualTo("9.50");
        assertThat(log.valorNovo()).isEqualTo("10.50");
        assertThat(log.codigoProduto()).isEqualTo("123");
    }

    @Test
    void deveAtualizarQuandoOPrecoExibidoAindaForOGravado() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("9.50")));
        when(atualizarPrecoProdutoOutputPort.atualizarPreco(15L, new BigDecimal("10.50"))).thenReturn(true);

        // Act: 9.5 e 9.50 são o mesmo preço
        useCase.executar("Maria", "1234", 15L, new BigDecimal("10.50"), new BigDecimal("9.5"));

        // Assert
        verify(atualizarPrecoProdutoOutputPort).atualizarPreco(15L, new BigDecimal("10.50"));
        assertThat(logsRegistrados()).singleElement().extracting(LogAlteracao::valorAntigo).isEqualTo("9.50");
    }

    @Test
    void naoDeveGravarNadaQuandoOPrecoMudouDesdeQueFoiExibido() {
        // Arrange: o app exibia 9.50, mas outra pessoa já gravou 12.00
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("12.00")));

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", 15L, new BigDecimal("10.50"),
                new BigDecimal("9.50")))
                .isInstanceOf(PrecoAlteradoException.class);
        verify(atualizarPrecoProdutoOutputPort, never()).atualizarPreco(any(), any());
        verifyNoInteractions(registrarLogAlteracaoOutputPort);
    }

    @Test
    void naoDeveGerarLinhaDeLogQuandoPrecoNaoMudou() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("9.50")));
        when(atualizarPrecoProdutoOutputPort.atualizarPreco(15L, new BigDecimal("9.50"))).thenReturn(true);

        // Act
        useCase.executar("Maria", "1234", 15L, new BigDecimal("9.5"), null);

        // Assert
        assertThat(logsRegistrados()).isEmpty();
    }

    @Test
    void naoDeveAtualizarProdutoInexistente() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.empty());

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", 15L, BigDecimal.ONE, null))
                .isInstanceOf(ProdutoNaoEncontradoException.class);
        verify(atualizarPrecoProdutoOutputPort, never()).atualizarPreco(any(), any());
        verifyNoInteractions(registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveFalharSemLogQuandoAtualizacaoNaoAlterarNenhumaLinha() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("9.50")));
        when(atualizarPrecoProdutoOutputPort.atualizarPreco(15L, new BigDecimal("1.00"))).thenReturn(false);

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", 15L, BigDecimal.ONE, null))
                .isInstanceOf(ProdutoNaoEncontradoException.class);
        verifyNoInteractions(registrarLogAlteracaoOutputPort);
    }

    @Test
    void devePropagarFalhaAoGravarLogParaDesfazerATransacao() {
        // Arrange
        when(buscarProdutoOutputPort.buscarPorIdBloqueando(15L)).thenReturn(Optional.of(produto("9.50")));
        when(atualizarPrecoProdutoOutputPort.atualizarPreco(15L, new BigDecimal("10.00"))).thenReturn(true);
        doThrow(new IllegalStateException("falha no log")).when(registrarLogAlteracaoOutputPort).registrar(any());

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", 15L, BigDecimal.TEN, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void naoDeveFazerNadaQuandoCredenciaisForemInvalidas() {
        // Arrange
        when(autenticarUsuarioInputPort.executar("Maria", "errada")).thenThrow(new CredenciaisInvalidasException());

        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("Maria", "errada", 15L, BigDecimal.ONE, null))
                .isInstanceOf(CredenciaisInvalidasException.class);
        verifyNoInteractions(buscarProdutoOutputPort, atualizarPrecoProdutoOutputPort,
                registrarLogAlteracaoOutputPort);
    }

    @Test
    void deveRejeitarIdOuPrecoInvalidoSemTocarNoBanco() {
        // Act / Assert
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", null, BigDecimal.ONE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", 0L, BigDecimal.ONE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", 1L, null, null))
                .isInstanceOf(PrecoInvalidoException.class);
        assertThatThrownBy(() -> useCase.executar("Maria", "1234", 1L, BigDecimal.ZERO, null))
                .isInstanceOf(PrecoInvalidoException.class);
        verifyNoInteractions(buscarProdutoOutputPort, atualizarPrecoProdutoOutputPort,
                registrarLogAlteracaoOutputPort);
    }

    @SuppressWarnings("unchecked")
    private List<LogAlteracao> logsRegistrados() {
        ArgumentCaptor<List<LogAlteracao>> captor = ArgumentCaptor.forClass(List.class);
        verify(registrarLogAlteracaoOutputPort).registrar(captor.capture());
        return captor.getValue();
    }

    private static Produto produto(String precoVenda) {
        return new Produto(15L, "123", "Produto", "UN", new BigDecimal(precoVenda), new BigDecimal("6.90"),
                "12345678", new BigDecimal("10.000"));
    }
}
