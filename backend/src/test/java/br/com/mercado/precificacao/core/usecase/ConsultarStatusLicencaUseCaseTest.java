package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.service.LicencaTestSupport;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static br.com.mercado.precificacao.core.service.LicencaTestSupport.AGORA;
import static br.com.mercado.precificacao.core.service.LicencaTestSupport.MAQUINA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ConsultarStatusLicencaUseCaseTest {
    private final LicencaTestSupport suporte = new LicencaTestSupport();
    private final ArmazenamentoLicencaOutputPort armazenamento = mock(ArmazenamentoLicencaOutputPort.class);
    private final IdentificacaoMaquinaOutputPort identificacao = mock(IdentificacaoMaquinaOutputPort.class);
    private final ConsultarStatusLicencaUseCase useCase = new ConsultarStatusLicencaUseCase(armazenamento,
            identificacao, suporte.service(), Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void deveInformarNaoAtivadaSemLicencaGravada() {
        when(armazenamento.ler()).thenReturn(Optional.empty());
        assertEquals(SituacaoLicenca.NAO_ATIVADA, useCase.executar().situacao());
        verifyNoInteractions(identificacao);
    }

    @Test
    void deveInformarInvalidaQuandoOArquivoFoiAdulterado() {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada("adulterado", AGORA)));
        assertEquals(SituacaoLicenca.INVALIDA, useCase.executar().situacao());
    }

    @Test
    void deveAvaliarALicencaDestaMaquina() {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada(suporte.tokenTeste(), AGORA)));
        when(identificacao.identificar()).thenReturn(MAQUINA);
        assertEquals(SituacaoLicenca.ATIVA, useCase.executar().situacao());

        when(identificacao.identificar()).thenReturn("OUTRA-MAQUINA");
        ConsultarStatusLicencaUseCase outraMaquina = new ConsultarStatusLicencaUseCase(armazenamento,
                identificacao, suporte.service(), Clock.fixed(AGORA, ZoneOffset.UTC));
        assertEquals(SituacaoLicenca.INVALIDA, outraMaquina.executar().situacao());
    }

    @Test
    void deveUsarOMaiorHorarioGuardadoParaDetectarRelogioAtrasado() {
        when(armazenamento.ler()).thenReturn(Optional.of(
                new LicencaArmazenada(suporte.tokenTeste(), AGORA.plusSeconds(86_400))));
        when(identificacao.identificar()).thenReturn(MAQUINA);
        assertEquals(SituacaoLicenca.RELOGIO_INCONSISTENTE, useCase.executar().situacao());
    }
}
