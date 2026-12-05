package br.com.mercado.precificacao.adapter.output.licenca;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IdentificacaoMaquinaAdapterTest {
    @TempDir
    Path pasta;

    @Test
    void deveUsarMachineGuidESeriaisNoWindowsLendoUmaUnicaVez() {
        ExecutorComando executor = mock(ExecutorComando.class);
        when(executor.executar(IdentificacaoMaquinaAdapter.COMANDO_WINDOWS))
                .thenReturn("abc-123\r\n  BIOS-9 \r\n\r\nPLACA-7\r\n");
        IdentificacaoMaquinaAdapter adapter = new IdentificacaoMaquinaAdapter("Windows 10", pasta, executor);

        assertEquals("abc-123|BIOS-9|PLACA-7", adapter.identificar());
        assertEquals("abc-123|BIOS-9|PLACA-7", adapter.identificar());
        verify(executor, times(1)).executar(IdentificacaoMaquinaAdapter.COMANDO_WINDOWS);
    }

    @Test
    void deveUsarMachineIdForaDoWindows() throws Exception {
        Path machineId = Files.writeString(pasta.resolve("machine-id"), "0f1e2d\n");
        IdentificacaoMaquinaAdapter adapter =
                new IdentificacaoMaquinaAdapter("Linux", machineId, mock(ExecutorComando.class));
        assertEquals("0f1e2d", adapter.identificar());
    }

    @Test
    void deveFalharSemIdentificacao() throws Exception {
        Path vazio = Files.writeString(pasta.resolve("vazio"), " \n");
        assertThrows(IllegalStateException.class,
                () -> new IdentificacaoMaquinaAdapter("Linux", vazio, mock(ExecutorComando.class)).identificar());
        assertThrows(UncheckedIOException.class, () -> new IdentificacaoMaquinaAdapter("Linux",
                pasta.resolve("inexistente"), mock(ExecutorComando.class)).identificar());
    }

    @Test
    void deveCriarComOSistemaAtual() {
        assertNotNull(new IdentificacaoMaquinaAdapter());
    }
}
