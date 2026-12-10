package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.model.ResultadoConfirmacaoLicenca;
import br.com.mercado.precificacao.port.input.ConfirmarLicencaNoLoginInputPort;
import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * No login, força a renovação da licença para que bloqueios e mudanças feitos no painel valham na hora,
 * sem esperar a renovação periódica. O login espera no máximo {@link #ESPERA_PADRAO}: sem internet ou com o
 * servidor lento, segue com o token atual, e a renovação termina em segundo plano.
 *
 * <p>Logins simultâneos compartilham a renovação que já está em andamento, em vez de enfileirar uma renovação
 * por login no pool.
 */
public final class ConfirmarLicencaNoLoginUseCase implements ConfirmarLicencaNoLoginInputPort {
    public static final Duration ESPERA_PADRAO = Duration.ofSeconds(5);

    private final RenovarLicencaInputPort renovarLicencaInputPort;
    private final Executor executor;
    private final Duration espera;
    private final Object trava = new Object();
    private CompletableFuture<Boolean> renovacaoEmAndamento;

    public ConfirmarLicencaNoLoginUseCase(RenovarLicencaInputPort renovarLicencaInputPort, Executor executor) {
        this(renovarLicencaInputPort, executor, ESPERA_PADRAO);
    }

    ConfirmarLicencaNoLoginUseCase(RenovarLicencaInputPort renovarLicencaInputPort, Executor executor,
                                   Duration espera) {
        this.renovarLicencaInputPort = renovarLicencaInputPort;
        this.executor = executor;
        this.espera = espera;
    }

    @Override
    public ResultadoConfirmacaoLicenca executar() {
        try {
            boolean renovada = renovacaoCompartilhada().get(espera.toMillis(), TimeUnit.MILLISECONDS);
            return renovada ? ResultadoConfirmacaoLicenca.CONFIRMADA : ResultadoConfirmacaoLicenca.SEM_LICENCA;
        } catch (TimeoutException | RejectedExecutionException exception) {
            return ResultadoConfirmacaoLicenca.SEM_RESPOSTA;
        } catch (ExecutionException exception) {
            return ResultadoConfirmacaoLicenca.FALHOU;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return ResultadoConfirmacaoLicenca.SEM_RESPOSTA;
        }
    }

    private CompletableFuture<Boolean> renovacaoCompartilhada() {
        synchronized (trava) {
            if (renovacaoEmAndamento == null || renovacaoEmAndamento.isDone()) {
                renovacaoEmAndamento = CompletableFuture
                        .supplyAsync(() -> renovarLicencaInputPort.executar(true), executor);
            }
            return renovacaoEmAndamento;
        }
    }
}
