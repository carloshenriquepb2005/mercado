package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RegistrarLoginUseCaseTest {
    @Test
    void deveContarOLoginNoDiaDeBrasilia() {
        RegistroUsoOutputPort uso = mock(RegistroUsoOutputPort.class);
        // 02h em UTC do dia 4 ainda é dia 3 em Brasília.
        Clock clock = Clock.fixed(Instant.parse("2026-12-04T02:00:00Z"), ZoneOffset.UTC);

        new RegistrarLoginUseCase(uso, clock).executar();

        verify(uso).registrarLogin(LocalDate.of(2026, 12, 3));
    }
}
