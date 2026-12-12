package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import br.com.mercado.precificacao.util.LogSeguro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Verifica a cada hora se a licença precisa ser renovada; o caso de uso só chama o servidor de
 * licenças quando a última emissão tem 6 horas ou mais. Falhas ficam no log e são tentadas de novo
 * na hora seguinte; o token atual continua valendo até o fim do aluguel (7 dias).
 */
@Configuration
@EnableScheduling
public class LicencaAgendamentoConfiguration {
    private static final Logger log = LoggerFactory.getLogger(LicencaAgendamentoConfiguration.class);
    private final RenovarLicencaInputPort renovarLicencaInputPort;

    public LicencaAgendamentoConfiguration(RenovarLicencaInputPort renovarLicencaInputPort) {
        this.renovarLicencaInputPort = renovarLicencaInputPort;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT1H")
    void renovarLicenca() {
        try {
            if (renovarLicencaInputPort.executar(false)) {
                log.info("Licença renovada no servidor de licenças.");
            }
        } catch (RuntimeException exception) {
            log.warn("Não foi possível renovar a licença agora: {}", LogSeguro.resumo(exception));
        }
    }
}
