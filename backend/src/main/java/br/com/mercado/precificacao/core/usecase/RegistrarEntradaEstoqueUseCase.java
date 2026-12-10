package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.EstoqueLimiteExcedidoException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.model.EntradaEstoque;
import br.com.mercado.precificacao.core.model.NovaEntradaEstoque;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.core.service.ProdutoService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.RegistrarEntradaEstoqueInputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.ExecutarEmTransacaoOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarEntradaEstoqueOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarLogAlteracaoOutputPort;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class RegistrarEntradaEstoqueUseCase implements RegistrarEntradaEstoqueInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final BuscarProdutoOutputPort buscarProdutoOutputPort;
    private final RegistrarEntradaEstoqueOutputPort registrarEntradaEstoqueOutputPort;
    private final RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort;
    private final ExecutarEmTransacaoOutputPort transacaoOutputPort;
    private final ProdutoService produtoService;
    private final LogAlteracaoService logAlteracaoService;
    private final Clock clock;

    public RegistrarEntradaEstoqueUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                                          BuscarProdutoOutputPort buscarProdutoOutputPort,
                                          RegistrarEntradaEstoqueOutputPort registrarEntradaEstoqueOutputPort,
                                          RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort,
                                          ExecutarEmTransacaoOutputPort transacaoOutputPort,
                                          ProdutoService produtoService,
                                          LogAlteracaoService logAlteracaoService,
                                          Clock clock) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.buscarProdutoOutputPort = buscarProdutoOutputPort;
        this.registrarEntradaEstoqueOutputPort = registrarEntradaEstoqueOutputPort;
        this.registrarLogAlteracaoOutputPort = registrarLogAlteracaoOutputPort;
        this.transacaoOutputPort = transacaoOutputPort;
        this.produtoService = produtoService;
        this.logAlteracaoService = logAlteracaoService;
        this.clock = clock;
    }

    @Override
    public EntradaEstoque executar(String username, String password, Long produtoId, BigDecimal quantidade,
                                   BigDecimal precoCusto, LocalDate dataVencimento) {
        Usuario usuario = autenticarUsuarioInputPort.executar(username, password);
        if (produtoId == null || produtoId <= 0) {
            throw new IllegalArgumentException("O ID do produto deve ser positivo.");
        }

        LocalDateTime dataHora = LocalDateTime.now(clock);
        NovaEntradaEstoque entrada = new NovaEntradaEstoque(
                produtoService.validarQuantidadeEntrada(quantidade),
                produtoService.validarPrecoCusto(precoCusto),
                dataHora.toLocalDate(),
                produtoService.validarDataVencimento(dataVencimento, dataHora.toLocalDate()),
                produtoService.limiteEstoque());

        // Leitura bloqueante, UPDATE e log na mesma transação: toda entrada registrada deixa o seu registro.
        return transacaoOutputPort.executar(() -> {
            Produto anterior = buscarProdutoOutputPort.buscarPorIdBloqueando(produtoId)
                    .orElseThrow(ProdutoNaoEncontradoException::new);

            if (!registrarEntradaEstoqueOutputPort.registrarEntrada(produtoId, entrada)) {
                throw falhaSemLinhaAlterada(produtoId);
            }

            Produto atualizado = buscarProdutoOutputPort.buscarPorId(produtoId)
                    .orElseThrow(ProdutoNaoEncontradoException::new);
            EntradaEstoque resultado = new EntradaEstoque(produtoId, estoqueOuZero(anterior),
                    estoqueOuZero(atualizado), anterior.getPrecoCusto(), atualizado.getPrecoCusto());
            registrarLogAlteracaoOutputPort.registrar(
                    logAlteracaoService.montarLogsEntrada(usuario, anterior, resultado, entrada, dataHora));
            return resultado;
        });
    }

    private RuntimeException falhaSemLinhaAlterada(Long produtoId) {
        return buscarProdutoOutputPort.buscarPorId(produtoId).isPresent()
                ? new EstoqueLimiteExcedidoException()
                : new ProdutoNaoEncontradoException();
    }

    private static BigDecimal estoqueOuZero(Produto produto) {
        return produto.getEstoqueAtual() == null ? BigDecimal.ZERO : produto.getEstoqueAtual();
    }
}
