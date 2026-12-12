package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.adapter.output.health.DatabaseHealthIndicator;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.model.TipoLicenca;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import br.com.mercado.precificacao.util.CapturaLog;
import ch.qos.logback.classic.Level;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CicloDeVidaLogConfigurationTest {
    private final DatabaseHealthIndicator banco = mock(DatabaseHealthIndicator.class);
    private final ConsultarStatusLicencaInputPort licenca = mock(ConsultarStatusLicencaInputPort.class);
    private final ConfigurableApplicationContext contexto = mock(ConfigurableApplicationContext.class);
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-12T22:13:19Z"), ZoneId.of("UTC"));
    private static final long MEU_PID = ProcessHandle.current().pid();

    @TempDir
    Path pasta;

    private CicloDeVidaLogConfiguration configuracao;

    private Path arquivoMarcador() {
        return pasta.resolve(MarcadorExecucao.NOME_ARQUIVO);
    }

    private CicloDeVidaLogConfiguration configuracao(boolean processoAnteriorExiste) {
        return new CicloDeVidaLogConfiguration(banco, licenca,
                new MarcadorExecucao(pasta.resolve("app.log").toString(), RELOGIO, pid -> processoAnteriorExiste));
    }

    @BeforeEach
    void setUp() {
        configuracao = configuracao(false);
        MockEnvironment ambiente = new MockEnvironment();
        ambiente.setProperty("app.versao", "1.0.0");
        ambiente.setProperty("local.server.port", "8080");
        ambiente.setProperty("logging.file.name", "logs/app-precificacao.log");
        ambiente.setProperty("spring.datasource.url",
                "jdbc:mysql://usuario:s3nh4@192.168.0.10:3306/mercado?user=root&password=segredo");
        when(contexto.getEnvironment()).thenReturn(ambiente);
        when(banco.health()).thenReturn(Health.up().build());
        when(licenca.executar()).thenReturn(status(SituacaoLicenca.ATIVA, TipoLicenca.TESTE));
    }

    @Test
    void devePublicarORetratoDaInstalacaoSemCredenciaisNemCnpj() {
        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.texto()).contains("API pronta: versao=1.0.0", "porta=8080",
                    "arquivoLog=logs/app-precificacao.log", "Banco legado configurado em 192.168.0.10:3306/mercado",
                    "Banco legado: acessível", "Licença: situacao=ATIVA tipo=TESTE diasRestantes=12");
            assertThat(captura.texto()).doesNotContain("s3nh4", "segredo", "root", "usuario", "12345678000190");
            assertThat(captura.eventos()).allSatisfy(evento -> assertThat(evento.getLevel()).isEqualTo(Level.INFO));
        }
    }

    @Test
    void deveAvisarComOrientacaoQuandoOBancoNaoRespondeNaPartida() {
        when(banco.health()).thenReturn(Health.down().build());

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.eventos()).filteredOn(evento -> evento.getLevel() == Level.WARN)
                    .singleElement().satisfies(evento -> assertThat(evento.getFormattedMessage())
                            .contains("INACESSÍVEL na partida", ".env"));
        }
    }

    @Test
    void deveEscreverTipoNenhumQuandoALicencaNuncaFoiAtivada() {
        when(licenca.executar()).thenReturn(status(SituacaoLicenca.NAO_ATIVADA, null));

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.texto()).contains("situacao=NAO_ATIVADA tipo=nenhum").doesNotContain("null");
        }
    }

    @Test
    void deveMostrarOPerfilPadraoQuandoNenhumEstaAtivo() {
        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.texto()).contains("perfis=[default]");
        }
    }

    @Test
    void deveAvisarQuandoALicencaNaoEstaAtiva() {
        when(licenca.executar()).thenReturn(status(SituacaoLicenca.EXPIRADA, TipoLicenca.PAGA));

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.eventos()).filteredOn(evento -> evento.getLevel() == Level.WARN)
                    .singleElement().satisfies(evento -> assertThat(evento.getFormattedMessage())
                            .contains("Licença NÃO está ativa: situacao=EXPIRADA tipo=PAGA", "LICENCA_INVALIDA"));
        }
    }

    @Test
    void naoDeveDerrubarAPartidaNemVazarAMensagemQuandoALicencaFalhar() {
        when(licenca.executar()).thenThrow(new IllegalStateException("cnpj 12345678000190 token abc"));

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.texto()).contains("Não foi possível consultar a situação da licença na partida",
                    "java.lang.IllegalStateException");
            assertThat(captura.texto()).doesNotContain("12345678000190", "abc");
        }
    }

    @Test
    void deveUsarValoresPadraoQuandoAsPropriedadesNaoExistem() {
        MockEnvironment vazio = new MockEnvironment();
        vazio.setProperty("server.port", "9090");
        when(contexto.getEnvironment()).thenReturn(vazio);

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.texto()).contains("versao=desconhecida", "porta=9090", "arquivoLog=console",
                    "Banco legado configurado em não configurado");
        }
    }

    @Test
    void naoDeveAvisarDeExecucaoAnteriorNaPrimeiraPartidaEDeveGravarOMarcador() throws Exception {
        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.texto()).doesNotContain("execução anterior");
            assertThat(Files.readString(arquivoMarcador()))
                    .isEqualTo("pid=" + MEU_PID + "\ninicio=2026-12-12T22:13:19Z\n");
        }
    }

    @Test
    void deveRegistrarQueAExecucaoAnteriorTerminouSemEncerramento() throws Exception {
        Files.writeString(arquivoMarcador(), "pid=4242\ninicio=2026-12-11T08:00:00-03:00\n");

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoFicarPronta(pronto());

            assertThat(captura.eventos()).filteredOn(evento -> evento.getFormattedMessage().contains("anterior"))
                    .singleElement().satisfies(evento -> {
                        assertThat(evento.getLevel()).isEqualTo(Level.INFO);
                        assertThat(evento.getFormattedMessage()).contains("PID 4242",
                                "iniciada em 2026-12-11T08:00:00-03:00", "terminou sem registrar encerramento",
                                "'3 - Parar'", "queda de energia");
                    });
            assertThat(Files.readString(arquivoMarcador())).startsWith("pid=" + MEU_PID);
        }
    }

    @Test
    void deveAvisarQuandoOProcessoDaExecucaoAnteriorAindaExiste() throws Exception {
        Files.writeString(arquivoMarcador(), "pid=4242\ninicio=2026-12-11T08:00:00-03:00\n");

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao(true).aoFicarPronta(pronto());

            assertThat(captura.eventos()).filteredOn(evento -> evento.getLevel() == Level.WARN)
                    .singleElement().satisfies(evento -> assertThat(evento.getFormattedMessage())
                            .contains("PID 4242", "ainda existe", "outra instância"));
        }
    }

    @Test
    void deveRegistrarODesligamentoEApagarOMarcador() {
        configuracao.aoFicarPronta(pronto());
        assertThat(arquivoMarcador()).exists();

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoEncerrar(new ContextClosedEvent(contexto));

            assertThat(captura.texto()).contains("API encerrando");
        }
        assertThat(arquivoMarcador()).doesNotExist();
    }

    @Test
    void aProximaPartidaAposODesligamentoNormalNaoDeveAvisarDeNada() {
        configuracao.aoFicarPronta(pronto());
        configuracao.aoEncerrar(new ContextClosedEvent(contexto));

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao(false).aoFicarPronta(pronto());

            assertThat(captura.texto()).doesNotContain("execução anterior");
        }
    }

    @Test
    void partidaQueFalhouNaoDeveDizerEncerrandoNemApagarOMarcadorDeOutraInstancia() throws Exception {
        Files.writeString(arquivoMarcador(), "pid=4242\ninicio=2026-12-11T08:00:00-03:00\n");

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            // O contexto é fechado sem a API ter ficado pronta (por exemplo, porta já ocupada).
            configuracao.aoEncerrar(new ContextClosedEvent(contexto));

            assertThat(captura.eventos()).isEmpty();
        }
        assertThat(Files.readString(arquivoMarcador())).startsWith("pid=4242");
    }

    @Test
    void sohDeveEncerrarUmaVezMesmoQueOEventoSeRepita() {
        configuracao.aoFicarPronta(pronto());

        try (CapturaLog captura = CapturaLog.de(CicloDeVidaLogConfiguration.class)) {
            configuracao.aoEncerrar(new ContextClosedEvent(contexto));
            configuracao.aoEncerrar(new ContextClosedEvent(contexto));

            assertThat(captura.eventos()).hasSize(1);
        }
    }

    private ApplicationReadyEvent pronto() {
        return new ApplicationReadyEvent(mock(SpringApplication.class), new String[0], contexto, Duration.ZERO);
    }

    private static StatusLicenca status(SituacaoLicenca situacao, TipoLicenca tipo) {
        return new StatusLicenca(situacao, tipo, "12345678000190", null, 12L, null, "mensagem");
    }
}
