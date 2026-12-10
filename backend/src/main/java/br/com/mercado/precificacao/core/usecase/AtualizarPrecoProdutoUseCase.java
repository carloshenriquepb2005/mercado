package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.PrecoAlteradoException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.core.service.ProdutoService;
import br.com.mercado.precificacao.port.input.AtualizarPrecoProdutoInputPort;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.AtualizarPrecoProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.ExecutarEmTransacaoOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarLogAlteracaoOutputPort;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

public final class AtualizarPrecoProdutoUseCase implements AtualizarPrecoProdutoInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final BuscarProdutoOutputPort buscarProdutoOutputPort;
    private final AtualizarPrecoProdutoOutputPort atualizarPrecoProdutoOutputPort;
    private final RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort;
    private final ExecutarEmTransacaoOutputPort transacaoOutputPort;
    private final ProdutoService produtoService;
    private final LogAlteracaoService logAlteracaoService;
    private final Clock clock;

    public AtualizarPrecoProdutoUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                                        BuscarProdutoOutputPort buscarProdutoOutputPort,
                                        AtualizarPrecoProdutoOutputPort atualizarPrecoProdutoOutputPort,
                                        RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort,
                                        ExecutarEmTransacaoOutputPort transacaoOutputPort,
                                        ProdutoService produtoService,
                                        LogAlteracaoService logAlteracaoService,
                                        Clock clock) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.buscarProdutoOutputPort = buscarProdutoOutputPort;
        this.atualizarPrecoProdutoOutputPort = atualizarPrecoProdutoOutputPort;
        this.registrarLogAlteracaoOutputPort = registrarLogAlteracaoOutputPort;
        this.transacaoOutputPort = transacaoOutputPort;
        this.produtoService = produtoService;
        this.logAlteracaoService = logAlteracaoService;
        this.clock = clock;
    }

    @Override
    public void executar(String username, String password, Long produtoId, BigDecimal novoPreco,
                        BigDecimal precoAnterior) {
        Usuario usuario = autenticarUsuarioInputPort.executar(username, password);
        if (produtoId == null || produtoId <= 0) {
            throw new IllegalArgumentException("O ID do produto deve ser positivo.");
        }

        BigDecimal precoNormalizado = produtoService.validarNovoPreco(novoPreco);
        LocalDateTime dataHora = LocalDateTime.now(clock);

        // Leitura bloqueante, UPDATE e log na mesma transação: todo preço alterado deixa o seu registro.
        transacaoOutputPort.executar(() -> {
            Produto atual = buscarProdutoOutputPort.buscarPorIdBloqueando(produtoId)
                    .orElseThrow(ProdutoNaoEncontradoException::new);
            // Conferência sob o bloqueio: se outra pessoa mudou o preço depois que o app o exibiu, nada é gravado.
            if (produtoService.precoMudou(precoAnterior, atual.getPrecoVenda())) {
                throw new PrecoAlteradoException();
            }
            if (!atualizarPrecoProdutoOutputPort.atualizarPreco(produtoId, precoNormalizado)) {
                throw new ProdutoNaoEncontradoException();
            }
            registrarLogAlteracaoOutputPort.registrar(
                    logAlteracaoService.montarLogsPreco(usuario, atual, precoNormalizado, dataHora));
        });
    }
}
