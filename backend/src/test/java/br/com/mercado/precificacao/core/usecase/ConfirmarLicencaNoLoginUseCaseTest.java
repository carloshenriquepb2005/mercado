package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.LicencaRecusadaException;
import br.com.mercado.precificacao.core.exception.ServidorLicencaIndisponivelException;
import br.com.mercado.precificacao.core.model.ResultadoConfirmacaoLicenca;
import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ConfirmarLicencaNoLoginUseCaseTest {
    private static final Executor NA_HORA = Runnable::run;
    private static final Executor NUNCA_RODA = tarefa -> { };

    private final RenovarLicencaInputPort renovar = mock(RenovarLicencaInputPort.class);

    @Test
    void deveForcarARenovacaoEConfirmar() {
        when(renovar.executar(true)).thenReturn(true);

        assertEquals(ResultadoConfirmacaoLicenca.CONFIRMADA,
                new ConfirmarLicencaNoLoginUseCase(renovar, NA_HORA).executar());
        verify(renovar).executar(true);
    }

    @Test
    void deveInformarQueNaoHaLicencaParaConfirmar() {
        when(renovar.executar(true)).thenReturn(false);

        assertEquals(ResultadoConfirmacaoLicenca.SEM_LICENCA,
                new ConfirmarLicencaNoLoginUseCase(renovar, NA_HORA).executar());
    }

    @Test
    void deveSeguirComOTokenAtualQuandoOServidorRecusaOuEstaIndisponivel() {
        when(renovar.executar(true))
                .thenThrow(new LicencaRecusadaException("Esta máquina não tem licença ativada."))
                .thenThrow(new ServidorLicencaIndisponivelException());
        ConfirmarLicencaNoLoginUseCase useCase = new ConfirmarLicencaNoLoginUseCase(renovar, NA_HORA);

        assertEquals(ResultadoConfirmacaoLicenca.FALHOU, useCase.executar());
        assertEquals(ResultadoConfirmacaoLicenca.FALHOU, useCase.executar());
    }

    @Test
    void naoDeveSegurarOLoginAlemDaEspera() {
        ConfirmarLicencaNoLoginUseCase useCase =
                new ConfirmarLicencaNoLoginUseCase(renovar, NUNCA_RODA, Duration.ofMillis(20));

        long inicio = System.nanoTime();
        assertEquals(ResultadoConfirmacaoLicenca.SEM_RESPOSTA, useCase.executar());
        assertTrue(Duration.ofNanos(System.nanoTime() - inicio).compareTo(Duration.ofSeconds(2)) < 0);
        assertEquals(Duration.ofSeconds(5), ConfirmarLicencaNoLoginUseCase.ESPERA_PADRAO);
    }

    @Test
    void loginsSimultaneosDevemCompartilharARenovacaoEmAndamento() {
        when(renovar.executar(true)).thenReturn(true);
        List<Runnable> tarefas = new ArrayList<>();
        ConfirmarLicencaNoLoginUseCase useCase =
                new ConfirmarLicencaNoLoginUseCase(renovar, tarefas::add, Duration.ofMillis(20));

        // Enquanto a renovação não roda, os logins esperam a mesma tarefa (e seguem após a espera).
        assertEquals(ResultadoConfirmacaoLicenca.SEM_RESPOSTA, useCase.executar());
        assertEquals(ResultadoConfirmacaoLicenca.SEM_RESPOSTA, useCase.executar());
        assertEquals(1, tarefas.size());

        tarefas.get(0).run();
        verify(renovar, times(1)).executar(true);

        // Terminada a renovação, o próximo login força outra.
        useCase.executar();
        assertEquals(2, tarefas.size());
    }

    @Test
    void deveSeguirQuandoNaoHaThreadDisponivel() {
        Executor lotado = tarefa -> {
            throw new RejectedExecutionException("lotado");
        };

        assertEquals(ResultadoConfirmacaoLicenca.SEM_RESPOSTA,
                new ConfirmarLicencaNoLoginUseCase(renovar, lotado).executar());
        verifyNoInteractions(renovar);
    }

    @Test
    void devePreservarAInterrupcaoDaThread() {
        Thread.currentThread().interrupt();

        assertEquals(ResultadoConfirmacaoLicenca.SEM_RESPOSTA,
                new ConfirmarLicencaNoLoginUseCase(renovar, NUNCA_RODA).executar());
        assertTrue(Thread.interrupted());
    }
}
