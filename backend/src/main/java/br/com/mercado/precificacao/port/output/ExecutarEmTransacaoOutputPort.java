package br.com.mercado.precificacao.port.output;

import java.util.function.Supplier;

/** Executa o bloco em uma única transação: se lançar exceção, tudo é desfeito. */
public interface ExecutarEmTransacaoOutputPort {
    <T> T executar(Supplier<T> acao);

    void executar(Runnable acao);
}
