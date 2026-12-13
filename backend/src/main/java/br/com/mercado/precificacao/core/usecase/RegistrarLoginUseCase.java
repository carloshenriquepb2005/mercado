package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.port.input.RegistrarLoginInputPort;
import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * Conta os logins por dia (horário de Brasília) para os gráficos do painel de licenças. É só estatística:
 * o relógio local não influencia a validade da licença.
 *
 * <p>A contagem só chega ao servidor de licenças dentro de uma renovação. A renovação do login acontece
 * <em>antes</em> do login ser contado e a periódica só roda com o token de 6 horas ou mais; sem mais nada, o
 * último login ficaria sem aparecer no painel até o login seguinte (dias, em mercado que entra pouco). Por isso,
 * depois de contar, este caso de uso pede uma renovação em segundo plano: o login nunca espera por ela nem
 * falha por causa dela, e, se não der (sem internet, servidor fora), a contagem segue guardada e vai na próxima.
 */
public final class RegistrarLoginUseCase implements RegistrarLoginInputPort {
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    private final RegistroUsoOutputPort registroUsoOutputPort;
    private final Clock clock;
    private final RenovarLicencaInputPort renovarLicencaInputPort;
    private final Executor executor;

    public RegistrarLoginUseCase(RegistroUsoOutputPort registroUsoOutputPort, Clock clock,
                                 RenovarLicencaInputPort renovarLicencaInputPort, Executor executor) {
        this.registroUsoOutputPort = registroUsoOutputPort;
        this.clock = clock;
        this.renovarLicencaInputPort = renovarLicencaInputPort;
        this.executor = executor;
    }

    @Override
    public void executar() {
        registroUsoOutputPort.registrarLogin(LocalDate.ofInstant(clock.instant(), BRASILIA));
        try {
            executor.execute(() -> renovarLicencaInputPort.executar(true));
        } catch (RejectedExecutionException exception) {
            // Fila cheia ou desligando: a contagem continua guardada e vai na próxima renovação.
        }
    }
}
