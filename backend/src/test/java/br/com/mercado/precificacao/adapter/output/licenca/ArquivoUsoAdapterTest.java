package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.util.CapturaLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArquivoUsoAdapterTest {
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 3);

    @TempDir
    Path pasta;

    @Test
    void deveSomarOsLoginsDoDiaEPersistirAoLadoDaLicenca() {
        ArquivoUsoAdapter adapter = new ArquivoUsoAdapter(pasta.resolve("dados").resolve("licenca.dat"));
        assertEquals(Map.of(), adapter.loginsPorDia());

        adapter.registrarLogin(HOJE.minusDays(1));
        adapter.registrarLogin(HOJE);
        adapter.registrarLogin(HOJE);

        assertEquals(Map.of(HOJE.minusDays(1), 1, HOJE, 2),
                new ArquivoUsoAdapter(pasta.resolve("dados").resolve("licenca.dat")).loginsPorDia());
        assertEquals(true, Files.isRegularFile(pasta.resolve("dados").resolve("uso.dat")));
    }

    @Test
    void deveGuardarSomenteOsUltimos31Dias() {
        ArquivoUsoAdapter adapter = new ArquivoUsoAdapter(pasta.resolve("licenca.dat"));
        adapter.registrarLogin(HOJE.minusDays(31));
        adapter.registrarLogin(HOJE.minusDays(30));
        adapter.registrarLogin(HOJE);

        assertEquals(Map.of(HOJE.minusDays(30), 1, HOJE, 1), adapter.loginsPorDia());
    }

    @Test
    void deveIgnorarLinhasInvalidas() throws IOException {
        Files.writeString(pasta.resolve("uso.dat"), "lixo\n2026-12-02=x\nontem=3\n2026-12-01=0\n2026-12-03=4\n");
        ArquivoUsoAdapter adapter = new ArquivoUsoAdapter(pasta.resolve("licenca.dat"));

        assertEquals(Map.of(HOJE, 4), adapter.loginsPorDia());
    }

    @Test
    void falhasDeArquivoDevemIrParaOLogComCaminhoEClasse() throws IOException {
        Path arquivoNoLugarDaPasta = Files.createFile(pasta.resolve("ocupado"));
        ArquivoUsoAdapter semPasta = new ArquivoUsoAdapter(arquivoNoLugarDaPasta.resolve("licenca.dat"));

        try (CapturaLog captura = CapturaLog.de(ArquivoUsoAdapter.class)) {
            semPasta.registrarLogin(HOJE);
            semPasta.loginsPorDia();
            Files.write(pasta.resolve("uso.dat"), new byte[]{(byte) 0xff, (byte) 0xfe, (byte) 0xff});
            new ArquivoUsoAdapter(pasta.resolve("licenca.dat")).loginsPorDia();

            assertTrue(captura.texto().contains(
                    "Não foi possível registrar o login para a estatística de uso em "));
            assertTrue(captura.texto().contains("ocupado"));
            assertTrue(captura.texto().contains("Arquivo de uso ilegível em"));
            assertTrue(captura.texto().contains("uso.dat"));
            assertTrue(captura.texto().contains("java.nio.charset.MalformedInputException"));
        }
    }

    @Test
    void naoDevePropagarFalhaDeLeituraOuGravacao() throws IOException {
        Path arquivoNoLugarDaPasta = Files.createFile(pasta.resolve("ocupado"));
        ArquivoUsoAdapter semPasta = new ArquivoUsoAdapter(arquivoNoLugarDaPasta.resolve("licenca.dat"));
        assertDoesNotThrow(() -> semPasta.registrarLogin(HOJE));
        assertEquals(Map.of(), semPasta.loginsPorDia());

        Files.write(pasta.resolve("uso.dat"), new byte[]{(byte) 0xff, (byte) 0xfe, (byte) 0xff});
        assertEquals(Map.of(), new ArquivoUsoAdapter(pasta.resolve("licenca.dat")).loginsPorDia());
    }
}
