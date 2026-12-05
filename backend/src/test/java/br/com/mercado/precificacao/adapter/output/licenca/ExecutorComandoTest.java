package br.com.mercado.precificacao.adapter.output.licenca;

import org.junit.jupiter.api.Test;

import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutorComandoTest {
    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    private final ExecutorComando executor = new ExecutorComando();

    @Test
    void deveDevolverASaidaDoComando() {
        assertTrue(executor.executar(List.of(JAVA, "-version")).contains("version"));
    }

    @Test
    void deveFalharQuandoOComandoTerminaComErro() {
        assertThrows(IllegalStateException.class,
                () -> executor.executar(List.of(JAVA, "-cp", ".", "ClasseQueNaoExiste")));
    }

    @Test
    void deveFalharQuandoOComandoNaoExiste() {
        assertThrows(UncheckedIOException.class, () -> executor.executar(List.of("comando-que-nao-existe-123")));
    }

    @Test
    void deveRepassarAInterrupcao() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(IllegalStateException.class, () -> executor.executar(List.of(JAVA, "-version")));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
