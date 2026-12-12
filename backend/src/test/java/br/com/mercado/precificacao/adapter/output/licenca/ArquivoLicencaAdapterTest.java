package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.util.CapturaLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArquivoLicencaAdapterTest {
    @TempDir
    Path pasta;

    @Test
    void deveGravarELerCriandoAPasta() {
        Path arquivo = pasta.resolve("PrecificacaoAPI").resolve("licenca.dat");
        ArquivoLicencaAdapter adapter = new ArquivoLicencaAdapter(arquivo);
        assertEquals(Optional.empty(), adapter.ler());

        LicencaArmazenada primeira = new LicencaArmazenada("token.um", Instant.ofEpochSecond(100));
        adapter.salvar(primeira);
        assertEquals(Optional.of(primeira), adapter.ler());

        LicencaArmazenada segunda = new LicencaArmazenada("token.dois", Instant.ofEpochSecond(200));
        adapter.salvar(segunda);
        assertEquals(Optional.of(segunda), adapter.ler());
        assertFalse(Files.exists(arquivo.resolveSibling("licenca.dat.tmp")));
    }

    @Test
    void gravacoesSimultaneasNaoDevemFalharNemDeixarTemporarios() throws Exception {
        // Vários logins renovando ao mesmo tempo disputavam o mesmo licenca.dat.tmp (seção 18).
        Path arquivo = pasta.resolve("licenca.dat");
        ArquivoLicencaAdapter adapter = new ArquivoLicencaAdapter(arquivo);
        ExecutorService threads = Executors.newFixedThreadPool(8);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<?>> gravacoes = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                LicencaArmazenada licenca = new LicencaArmazenada("token." + i, Instant.ofEpochSecond(100 + i));
                gravacoes.add(threads.submit(() -> {
                    largada.await();
                    adapter.salvar(licenca);
                    return null;
                }));
            }
            largada.countDown();
            for (Future<?> gravacao : gravacoes) {
                gravacao.get(10, TimeUnit.SECONDS);
            }
        } finally {
            threads.shutdownNow();
        }

        assertTrue(adapter.ler().orElseThrow().token().startsWith("token."));
        try (Stream<Path> arquivos = Files.list(pasta)) {
            assertEquals(List.of(arquivo), arquivos.toList());
        }
    }

    @Test
    void deveTratarArquivoCorrompidoComoAusente() throws Exception {
        Path arquivo = pasta.resolve("licenca.dat");
        ArquivoLicencaAdapter adapter = new ArquivoLicencaAdapter(arquivo);

        Files.writeString(arquivo, "somente-uma-linha");
        assertEquals(Optional.empty(), adapter.ler());

        Files.writeString(arquivo, " \n100\n");
        assertEquals(Optional.empty(), adapter.ler());

        Files.writeString(arquivo, "token\nnao-numero\n");
        assertEquals(Optional.empty(), adapter.ler());

        Files.write(arquivo, new byte[]{(byte) 0xC3, (byte) 0x28, '\n', '1'});
        assertEquals(Optional.empty(), adapter.ler());

        assertEquals(Optional.empty(), new ArquivoLicencaAdapter(pasta).ler());
    }

    @Test
    void arquivoIlegivelDeveIrParaOLogComCaminhoEClasseSemOConteudo() throws Exception {
        Path arquivo = pasta.resolve("licenca.dat");
        Files.writeString(arquivo, "token-secreto\nnao-numero\n");

        try (CapturaLog captura = CapturaLog.de(ArquivoLicencaAdapter.class)) {
            assertEquals(Optional.empty(), new ArquivoLicencaAdapter(arquivo).ler());

            assertTrue(captura.texto().contains("Arquivo de licença ilegível em " + arquivo.toAbsolutePath()));
            assertTrue(captura.texto().contains("java.lang.NumberFormatException"));
            assertFalse(captura.texto().contains("token-secreto"));
            assertFalse(captura.texto().contains("nao-numero"));
        }
    }

    @Test
    void deveApagarOTemporarioQuandoATrocaDoArquivoFalhar() throws Exception {
        // Arrange: uma pasta não vazia no lugar do arquivo faz a troca falhar depois de o temporário existir
        Path arquivo = pasta.resolve("licenca.dat");
        Files.createDirectories(arquivo);
        Files.writeString(arquivo.resolve("dentro.txt"), "x");
        ArquivoLicencaAdapter adapter = new ArquivoLicencaAdapter(arquivo);

        // Act / Assert
        assertThrows(UncheckedIOException.class,
                () -> adapter.salvar(new LicencaArmazenada("t", Instant.EPOCH)));
        try (Stream<Path> arquivos = Files.list(pasta)) {
            assertEquals(List.of(arquivo), arquivos.toList());
        }
    }

    @Test
    void apagarSemFalharNaoDevePropagarFalhaDeExclusaoNemTemporarioAusente() throws Exception {
        // Pasta não vazia: deleteIfExists lança DirectoryNotEmptyException, que não pode escapar.
        Path naoVazia = Files.createDirectories(pasta.resolve("naoVazia"));
        Files.writeString(naoVazia.resolve("dentro.txt"), "x");

        ArquivoLicencaAdapter.apagarSemFalhar(naoVazia);
        ArquivoLicencaAdapter.apagarSemFalhar(null);
        ArquivoLicencaAdapter.apagarSemFalhar(pasta.resolve("inexistente.tmp"));

        assertTrue(Files.exists(naoVazia.resolve("dentro.txt")));
    }

    @Test
    void deveFalharAoGravarEmPastaImpossivel() throws Exception {
        Path arquivoNoLugarDaPasta = Files.writeString(pasta.resolve("ocupado"), "x");
        ArquivoLicencaAdapter adapter = new ArquivoLicencaAdapter(arquivoNoLugarDaPasta.resolve("licenca.dat"));
        assertThrows(UncheckedIOException.class,
                () -> adapter.salvar(new LicencaArmazenada("t", Instant.EPOCH)));
    }
}
