package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.port.input.RegistrarLoginInputPort;
import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Conta os logins por dia (horário de Brasília) para os gráficos do painel de licenças. É só estatística:
 * o relógio local não influencia a validade da licença.
 */
public final class RegistrarLoginUseCase implements RegistrarLoginInputPort {
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    private final RegistroUsoOutputPort registroUsoOutputPort;
    private final Clock clock;

    public RegistrarLoginUseCase(RegistroUsoOutputPort registroUsoOutputPort, Clock clock) {
        this.registroUsoOutputPort = registroUsoOutputPort;
        this.clock = clock;
    }

    @Override
    public void executar() {
        registroUsoOutputPort.registrarLogin(LocalDate.ofInstant(clock.instant(), BRASILIA));
    }
}
