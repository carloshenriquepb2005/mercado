package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.util.CapturaLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class MarcadorExecucaoTest {
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-12-12T22:13:19Z"), ZoneId.of("America/Sao_Paulo"));

    @TempDir
    Path pasta;

    private MarcadorExecucao marcador(boolean processoExiste) {
        return new MarcadorExecucao(pasta.resolve("app.log").toString(), RELOGIO, pid -> processoExiste);
    }

    private Path arquivoMarcador() {
        return pasta.resolve(MarcadorExecucao.NOME_ARQUIVO);
    }

    @Test
    void deveGravarOMarcadorAoLadoDoLogComPidEHoraDeSaoPaulo() throws Exception {
        marcador(false).registrar(4242);

        assertThat(Files.readString(arquivoMarcador())).isEqualTo("pid=4242\ninicio=2026-12-12T19:13:19-03:00\n");
    }

    @Test
    void deveGravarAHoraSemFracaoDeSegundo() throws Exception {
        Clock comFracao = Clock.fixed(Instant.parse("2026-12-12T22:13:19.532530500Z"), ZoneId.of("America/Sao_Paulo"));

        new MarcadorExecucao(pasta.resolve("app.log").toString(), comFracao, pid -> false).registrar(1);

        assertThat(Files.readString(arquivoMarcador())).contains("inicio=2026-12-12T19:13:19-03:00\n");
    }

    @Test
    void deveLerAExecucaoAnteriorEInformarSeOProcessoAindaExiste() {
        marcador(false).registrar(4242);

        assertThat(marcador(false).lerAnterior()).hasValueSatisfying(anterior -> {
            assertThat(anterior.pid()).isEqualTo(4242);
            assertThat(anterior.inicio()).isEqualTo("2026-12-12T19:13:19-03:00");
            assertThat(anterior.aindaExiste()).isFalse();
        });
        assertThat(marcador(true).lerAnterior()).hasValueSatisfying(anterior ->
                assertThat(anterior.aindaExiste()).isTrue());
    }

    @Test
    void naoDeveHaverExecucaoAnteriorNaPrimeiraPartida() {
        assertThat(marcador(false).lerAnterior()).isEmpty();
    }

    @Test
    void deveApagarOMarcadorSoQuandoForDaPropriaExecucao() {
        MarcadorExecucao marcador = marcador(false);
        marcador.registrar(4242);

        marcador.remover(9999);
        assertThat(arquivoMarcador()).exists();

        marcador.remover(4242);
        assertThat(arquivoMarcador()).doesNotExist();
    }

    @Test
    void deveIgnorarMarcadorIlegivel() throws Exception {
        for (String conteudo : new String[] {"", "lixo", "pid=abc\ninicio=x\n", "inicio=2026-12-12\n"}) {
            Files.writeString(arquivoMarcador(), conteudo);

            assertThat(marcador(false).lerAnterior()).as(conteudo).isEmpty();
        }
        Files.write(arquivoMarcador(), new byte[] {(byte) 0xff, (byte) 0xfe, (byte) 0xff});
        assertThat(marcador(false).lerAnterior()).isEmpty();
    }

    @Test
    void deveUsarInicioDesconhecidoQuandoOMarcadorSoTemOPid() throws Exception {
        Files.writeString(arquivoMarcador(), "pid=77\n");

        assertThat(marcador(false).lerAnterior()).hasValueSatisfying(anterior ->
                assertThat(anterior.inicio()).isEqualTo("desconhecido"));
    }

    @Test
    void naoDeveFazerNadaQuandoOLogVaiSoParaOConsole() {
        for (String semArquivo : new String[] {"", "  ", null}) {
            MarcadorExecucao marcador = new MarcadorExecucao(semArquivo, RELOGIO, pid -> true);

            marcador.registrar(1);
            marcador.remover(1);

            assertThat(marcador.lerAnterior()).isEmpty();
        }
        assertThat(pasta).isEmptyDirectory();
    }

    @Test
    void naoDevePropagarFalhaDeGravacaoENemVazarAMensagem() {
        Path semPasta = pasta.resolve("nao-existe").resolve("app.log");
        MarcadorExecucao marcador = new MarcadorExecucao(semPasta.toString(), RELOGIO, pid -> false);

        try (CapturaLog captura = CapturaLog.de(MarcadorExecucao.class)) {
            marcador.registrar(1);

            assertThat(captura.texto()).contains("Não foi possível gravar o marcador de execução em",
                    MarcadorExecucao.NOME_ARQUIVO, "java.nio.file.NoSuchFileException");
        }
    }

    @Test
    void oConstrutorPadraoDeveEnxergarOProprioProcessoComoVivo() {
        MarcadorExecucao marcador = new MarcadorExecucao(pasta.resolve("app.log").toString(), RELOGIO);
        marcador.registrar(ProcessHandle.current().pid());

        assertThat(marcador.lerAnterior()).hasValueSatisfying(anterior ->
                assertThat(anterior.aindaExiste()).isTrue());
    }
}
