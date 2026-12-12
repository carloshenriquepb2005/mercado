package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.adapter.output.health.DatabaseHealthIndicator;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import br.com.mercado.precificacao.util.LogSeguro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Status;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

import java.util.Arrays;

/**
 * Registra o retrato da instalação quando a API fica pronta e o desligamento. É a primeira coisa a ler ao receber um
 * log do cliente: versão, Java, porta, banco, arquivo de log e situação da licença, e se o banco respondeu.
 *
 * <p>Só entram dados de operação. Nunca usuário/senha do banco (o endereço sai sem a query string), CNPJ ou token.
 */
@Configuration
public class CicloDeVidaLogConfiguration {
    private static final Logger log = LoggerFactory.getLogger(CicloDeVidaLogConfiguration.class);

    private final DatabaseHealthIndicator bancoHealthIndicator;
    private final ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort;
    private final MarcadorExecucao marcadorExecucao;
    /** Só uma instância que chegou a ficar pronta registra o encerramento e apaga o marcador. */
    private volatile boolean pronta;

    public CicloDeVidaLogConfiguration(DatabaseHealthIndicator bancoHealthIndicator,
                                       ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort,
                                       MarcadorExecucao marcadorExecucao) {
        this.bancoHealthIndicator = bancoHealthIndicator;
        this.consultarStatusLicencaInputPort = consultarStatusLicencaInputPort;
        this.marcadorExecucao = marcadorExecucao;
    }

    @EventListener
    void aoFicarPronta(ApplicationReadyEvent evento) {
        Environment ambiente = evento.getApplicationContext().getEnvironment();
        String[] perfis = ambiente.getActiveProfiles().length > 0
                ? ambiente.getActiveProfiles() : ambiente.getDefaultProfiles();
        log.info("API pronta: versao={} java={} porta={} perfis={} arquivoLog={}",
                ambiente.getProperty("app.versao", "desconhecida"), System.getProperty("java.version"),
                ambiente.getProperty("local.server.port", ambiente.getProperty("server.port", "?")),
                Arrays.toString(perfis), ambiente.getProperty("logging.file.name", "console"));
        log.info("Banco legado configurado em {}",
                LogSeguro.enderecoBanco(ambiente.getProperty("spring.datasource.url")));
        registrarExecucaoAnterior();
        registrarBanco();
        registrarLicenca();
    }

    @EventListener
    void aoEncerrar(ContextClosedEvent evento) {
        // Uma partida que falhou (porta ocupada, por exemplo) também fecha o contexto, mas não pode apagar o
        // marcador nem dizer "encerrando" no lugar da instância que continua rodando.
        if (!pronta) {
            return;
        }
        pronta = false;
        // Só existe em desligamento educado (Ctrl+C, SIGTERM). O "3 - Parar" e o "4 - Reiniciar" do pacote
        // finalizam o processo à força (Stop-ScheduledTask / Stop-Process -Force), e queda de energia também:
        // nesses casos a linha não é escrita (testado) e o marcador fica para a próxima partida avisar.
        log.info("API encerrando: o processo recebeu um pedido de desligamento normal");
        marcadorExecucao.remover(ProcessHandle.current().pid());
    }

    /**
     * Compara com o marcador deixado pela execução anterior: se ele ainda existe, aquela execução não passou pelo
     * desligamento normal. Em seguida grava o marcador desta.
     */
    private void registrarExecucaoAnterior() {
        marcadorExecucao.lerAnterior().ifPresent(anterior -> {
            if (anterior.aindaExiste()) {
                log.warn("O PID {} da execução anterior (iniciada em {}) ainda existe: pode haver outra instância "
                        + "da API em execução", anterior.pid(), anterior.inicio());
            } else {
                log.info("A execução anterior (PID {}, iniciada em {}) terminou sem registrar encerramento: parada "
                        + "forçada pelo '3 - Parar' ou '4 - Reiniciar', queda de energia ou falha do processo",
                        anterior.pid(), anterior.inicio());
            }
        });
        marcadorExecucao.registrar(ProcessHandle.current().pid());
        pronta = true;
    }

    private void registrarBanco() {
        if (Status.UP.equals(bancoHealthIndicator.health().getStatus())) {
            log.info("Banco legado: acessível");
        } else {
            log.warn("Banco legado: INACESSÍVEL na partida; confira o .env (endereço, usuário, senha) e se o "
                    + "computador do banco está ligado");
        }
    }

    private void registrarLicenca() {
        try {
            StatusLicenca status = consultarStatusLicencaInputPort.executar();
            if (status.ativa()) {
                log.info("Licença: situacao={} tipo={} diasRestantes={}", status.situacao(), status.tipo(),
                        status.diasRestantes());
            } else {
                log.warn("Licença NÃO está ativa: situacao={} tipo={}; a API recusa as chamadas com 403 "
                        + "LICENCA_INVALIDA até ser ativada ou renovada", status.situacao(),
                        status.tipo() == null ? "nenhum" : status.tipo());
            }
        } catch (RuntimeException exception) {
            log.warn("Não foi possível consultar a situação da licença na partida: {}", LogSeguro.resumo(exception));
        }
    }
}
