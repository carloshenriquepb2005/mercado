package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.port.output.ExecutarEmTransacaoOutputPort;

import java.util.function.Supplier;

/** Dublê de teste: executa o bloco direto, sem transação real. */
final class TransacaoDireta implements ExecutarEmTransacaoOutputPort {
    @Override
    public <T> T executar(Supplier<T> acao) {
        return acao.get();
    }

    @Override
    public void executar(Runnable acao) {
        acao.run();
    }
}
