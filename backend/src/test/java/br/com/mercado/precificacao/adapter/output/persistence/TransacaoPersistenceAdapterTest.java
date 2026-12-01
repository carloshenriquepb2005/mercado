package br.com.mercado.precificacao.adapter.output.persistence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransacaoPersistenceAdapterTest {
    private PlatformTransactionManager transactionManager;
    private TransacaoPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        transactionManager = mock(PlatformTransactionManager.class);
        TransactionStatus status = new SimpleTransactionStatus();
        when(transactionManager.getTransaction(any())).thenReturn(status);
        adapter = new TransacaoPersistenceAdapter(new TransactionTemplate(transactionManager));
    }

    @Test
    void deveExecutarOBlocoEConfirmarATransacao() {
        // Act
        String resultado = adapter.executar(() -> "ok");

        // Assert
        assertThat(resultado).isEqualTo("ok");
        verify(transactionManager).commit(any());
        verify(transactionManager, never()).rollback(any());
    }

    @Test
    void deveExecutarBlocoSemRetornoEConfirmarATransacao() {
        // Arrange
        AtomicBoolean executou = new AtomicBoolean();

        // Act
        adapter.executar(() -> executou.set(true));

        // Assert
        assertThat(executou).isTrue();
        verify(transactionManager).commit(any());
    }

    @Test
    void deveDesfazerATransacaoQuandoOBlocoSemRetornoFalhar() {
        // Arrange
        Runnable bloco = () -> {
            throw new IllegalStateException("falha");
        };

        // Act / Assert
        assertThatThrownBy(() -> adapter.executar(bloco)).isInstanceOf(IllegalStateException.class);
        verify(transactionManager).rollback(any());
        verify(transactionManager, never()).commit(any());
    }

    @Test
    void deveDesfazerATransacaoQuandoOBlocoComRetornoFalhar() {
        // Arrange
        Supplier<String> bloco = () -> {
            throw new IllegalStateException("falha");
        };

        // Act / Assert
        assertThatThrownBy(() -> adapter.executar(bloco)).isInstanceOf(IllegalStateException.class);
        verify(transactionManager).rollback(any());
        verify(transactionManager, never()).commit(any());
    }
}
