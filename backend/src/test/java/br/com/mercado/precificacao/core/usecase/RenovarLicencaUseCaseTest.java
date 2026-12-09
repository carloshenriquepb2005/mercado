package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.ServidorLicencaIndisponivelException;
import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.service.LicencaTestSupport;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;
import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;
import br.com.mercado.precificacao.port.output.ServidorLicencaOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static br.com.mercado.precificacao.core.service.LicencaTestSupport.AGORA;
import static br.com.mercado.precificacao.core.service.LicencaTestSupport.MAQUINA;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RenovarLicencaUseCaseTest {
    private final LicencaTestSupport suporte = new LicencaTestSupport();
    private final ArmazenamentoLicencaOutputPort armazenamento = mock(ArmazenamentoLicencaOutputPort.class);
    private final IdentificacaoMaquinaOutputPort identificacao = mock(IdentificacaoMaquinaOutputPort.class);
    private final ServidorLicencaOutputPort servidor = mock(ServidorLicencaOutputPort.class);

    private final RegistroUsoOutputPort uso = mock(RegistroUsoOutputPort.class);
    private final Map<LocalDate, Integer> logins = Map.of(LocalDate.of(2026, 12, 3), 4);

    @BeforeEach
    void setUp() {
        when(identificacao.identificar()).thenReturn(MAQUINA);
        when(uso.loginsPorDia()).thenReturn(logins);
    }

    @Test
    void naoDeveChamarOServidorSemLicencaAtivada() {
        when(armazenamento.ler()).thenReturn(Optional.empty());
        assertFalse(useCase(AGORA).executar(true));
        verifyNoInteractions(servidor);
    }

    @Test
    void naoDeveRenovarAntesDeSeisHorasSemForcar() {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada(suporte.tokenTeste(), AGORA)));
        assertFalse(useCase(AGORA.plusSeconds(3600)).executar(false));
        verifyNoInteractions(servidor);
    }

    @Test
    void deveRenovarDepoisDeSeisHorasEGuardarONovoToken() {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada(suporte.tokenTeste(), AGORA)));
        Instant depois = AGORA.plusSeconds(7 * 3600);
        String novo = suporte.token("TESTE", "ATIVA", AGORA, AGORA.plusSeconds(29 * 86_400L), depois,
                depois.plusSeconds(7 * 86_400L), suporte.fingerprint());
        when(servidor.renovar(suporte.fingerprint(), logins)).thenReturn(novo);

        assertTrue(useCase(depois).executar(false));
        verify(armazenamento).salvar(new LicencaArmazenada(novo, depois));
    }

    @Test
    void deveRenovarNaHoraQuandoForcado() {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada(suporte.tokenTeste(), AGORA)));
        when(servidor.renovar(suporte.fingerprint(), logins)).thenReturn(suporte.tokenTeste());
        assertTrue(useCase(AGORA).executar(true));
        verify(armazenamento).salvar(new LicencaArmazenada(suporte.tokenTeste(), AGORA));
    }

    @Test
    void deveManterOTokenAtualQuandoOServidorEstaIndisponivel() {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada("invalido", AGORA)));
        when(servidor.renovar(any(), anyMap())).thenThrow(new ServidorLicencaIndisponivelException());
        assertThrows(ServidorLicencaIndisponivelException.class, () -> useCase(AGORA).executar(false));
        verify(armazenamento, never()).salvar(any());
    }

    private RenovarLicencaUseCase useCase(Instant agora) {
        return new RenovarLicencaUseCase(armazenamento, identificacao, servidor, uso, suporte.service(),
                Clock.fixed(agora, ZoneOffset.UTC));
    }
}
