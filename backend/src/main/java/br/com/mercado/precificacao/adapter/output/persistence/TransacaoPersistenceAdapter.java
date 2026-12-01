package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.port.output.ExecutarEmTransacaoOutputPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/**
 * Fronteira transacional dos casos de uso. Os métodos {@code @Transactional} dos demais adapters
 * participam desta transação (propagação REQUIRED).
 */
@Component
public class TransacaoPersistenceAdapter implements ExecutarEmTransacaoOutputPort {
    private final TransactionTemplate transactionTemplate;

    public TransacaoPersistenceAdapter(TransactionTemplate transactionTemplate) {
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public <T> T executar(Supplier<T> acao) {
        return transactionTemplate.execute(status -> acao.get());
    }

    @Override
    public void executar(Runnable acao) {
        transactionTemplate.executeWithoutResult(status -> acao.run());
    }
}
