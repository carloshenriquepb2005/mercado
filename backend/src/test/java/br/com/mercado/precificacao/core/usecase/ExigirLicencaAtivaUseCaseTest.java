package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExigirLicencaAtivaUseCaseTest {
    private final ConsultarStatusLicencaInputPort consultar = mock(ConsultarStatusLicencaInputPort.class);
    private final ExigirLicencaAtivaUseCase useCase = new ExigirLicencaAtivaUseCase(consultar);

    @Test
    void deveLiberarLicencaAtiva() {
        when(consultar.executar()).thenReturn(status(SituacaoLicenca.ATIVA));
        assertDoesNotThrow(useCase::executar);
    }

    @Test
    void deveBloquearDemaisSituacoesComAMensagemDaSituacao() {
        for (SituacaoLicenca situacao : SituacaoLicenca.values()) {
            if (situacao == SituacaoLicenca.ATIVA) {
                continue;
            }
            when(consultar.executar()).thenReturn(status(situacao));
            LicencaInvalidaException exception = assertThrows(LicencaInvalidaException.class, useCase::executar);
            assertEquals(situacao, exception.getSituacao());
            assertEquals("mensagem " + situacao, exception.getMessage());
        }
    }

    private static StatusLicenca status(SituacaoLicenca situacao) {
        return new StatusLicenca(situacao, null, null, null, null, null, "mensagem " + situacao);
    }
}
