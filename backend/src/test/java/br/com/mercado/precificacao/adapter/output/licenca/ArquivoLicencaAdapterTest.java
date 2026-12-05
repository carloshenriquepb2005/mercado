package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
    void deveFalharAoGravarEmPastaImpossivel() throws Exception {
        Path arquivoNoLugarDaPasta = Files.writeString(pasta.resolve("ocupado"), "x");
        ArquivoLicencaAdapter adapter = new ArquivoLicencaAdapter(arquivoNoLugarDaPasta.resolve("licenca.dat"));
        assertThrows(UncheckedIOException.class,
                () -> adapter.salvar(new LicencaArmazenada("t", Instant.EPOCH)));
    }
}
