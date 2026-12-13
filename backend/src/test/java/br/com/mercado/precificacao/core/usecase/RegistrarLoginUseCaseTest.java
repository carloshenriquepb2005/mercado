package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class RegistrarLoginUseCaseTest {
    private static final Executor NA_HORA = Runnable::run;
    // 02h em UTC do dia 4 ainda é dia 3 em Brasília.
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-04T02:00:00Z"), ZoneOffset.UTC);
    private final RegistroUsoOutputPort uso = mock(RegistroUsoOutputPort.class);
    private final RenovarLicencaInputPort renovar = mock(RenovarLicencaInputPort.class);

    @Test
    void deveContarOLoginNoDiaDeBrasilia() {
        new RegistrarLoginUseCase(uso, clock, renovar, NA_HORA).executar();

        verify(uso).registrarLogin(LocalDate.of(2026, 12, 3));
    }

    @Test
    void deveEnviarAContagemDepoisDeContarForcandoARenovacao() {
        new RegistrarLoginUseCase(uso, clock, renovar, NA_HORA).executar();

        InOrder ordem = inOrder(uso, renovar);
        ordem.verify(uso).registrarLogin(LocalDate.of(2026, 12, 3));
        ordem.verify(renovar).executar(true);
    }

    @Test
    void naoDeveEsperarARenovacaoNemDependerDela() {
        Executor adiado = tarefa -> { };

        new RegistrarLoginUseCase(uso, clock, renovar, adiado).executar();

        verify(uso).registrarLogin(LocalDate.of(2026, 12, 3));
        verify(renovar, never()).executar(anyBoolean());
    }

    @Test
    void naoDeveFalharOLoginQuandoAFilaDeEnvioRecusaATarefa() {
        Executor recusa = tarefa -> { throw new RejectedExecutionException("fila cheia"); };

        assertThatCode(() -> new RegistrarLoginUseCase(uso, clock, renovar, recusa).executar())
                .doesNotThrowAnyException();

        verify(uso).registrarLogin(LocalDate.of(2026, 12, 3));
    }
}
