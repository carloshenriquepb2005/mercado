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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static br.com.mercado.precificacao.core.service.LicencaTestSupport.AGORA;
import static br.com.mercado.precificacao.core.service.LicencaTestSupport.MAQUINA;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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

    @Test
    void renovacoesForcadasSimultaneasDevemIrUmaVezSoAoServidor() throws Exception {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada(suporte.tokenTeste(), AGORA)));
        CountDownLatch servidorChamado = new CountDownLatch(1);
        CountDownLatch liberarServidor = new CountDownLatch(1);
        when(servidor.renovar(suporte.fingerprint(), logins)).thenAnswer(chamada -> {
            servidorChamado.countDown();
            assertTrue(liberarServidor.await(5, TimeUnit.SECONDS));
            return suporte.tokenTeste();
        });
        RenovarLicencaUseCase useCase = useCase(AGORA);
        ExecutorService threads = Executors.newFixedThreadPool(5);
        try {
            List<Future<Boolean>> resultados = new ArrayList<>();
            resultados.add(threads.submit(() -> useCase.executar(true)));
            assertTrue(servidorChamado.await(5, TimeUnit.SECONDS));
            for (int i = 0; i < 4; i++) {
                resultados.add(threads.submit(() -> useCase.executar(true)));
            }
            Thread.sleep(100);
            liberarServidor.countDown();

            for (Future<Boolean> resultado : resultados) {
                assertTrue(resultado.get(5, TimeUnit.SECONDS));
            }
        } finally {
            threads.shutdownNow();
        }
        verify(servidor, times(1)).renovar(any(), anyMap());
        verify(armazenamento, times(1)).salvar(any());

        // Terminada a renovação, o próximo login força uma nova.
        assertTrue(useCase.executar(true));
        verify(servidor, times(2)).renovar(any(), anyMap());
    }

    @Test
    void quemEsperaARenovacaoForcadaRecebeAMesmaFalha() throws Exception {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada(suporte.tokenTeste(), AGORA)));
        CountDownLatch servidorChamado = new CountDownLatch(1);
        CountDownLatch liberarServidor = new CountDownLatch(1);
        when(servidor.renovar(any(), anyMap())).thenAnswer(chamada -> {
            servidorChamado.countDown();
            assertTrue(liberarServidor.await(5, TimeUnit.SECONDS));
            throw new ServidorLicencaIndisponivelException();
        });
        RenovarLicencaUseCase useCase = useCase(AGORA);
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> primeira = threads.submit(() -> useCase.executar(true));
            assertTrue(servidorChamado.await(5, TimeUnit.SECONDS));
            Future<Boolean> segunda = threads.submit(() -> useCase.executar(true));
            Thread.sleep(100);
            liberarServidor.countDown();

            for (Future<Boolean> resultado : List.of(primeira, segunda)) {
                java.util.concurrent.ExecutionException falha =
                        assertThrows(java.util.concurrent.ExecutionException.class,
                                () -> resultado.get(5, TimeUnit.SECONDS));
                assertTrue(falha.getCause() instanceof ServidorLicencaIndisponivelException);
            }
        } finally {
            threads.shutdownNow();
        }
        verify(servidor, times(1)).renovar(any(), anyMap());
        verify(armazenamento, never()).salvar(any());
    }

    @Test
    void quemEsperaARenovacaoForcadaRecebeTambemUmErroQueNaoEExcecao() throws Exception {
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada(suporte.tokenTeste(), AGORA)));
        CountDownLatch servidorChamado = new CountDownLatch(1);
        CountDownLatch liberarServidor = new CountDownLatch(1);
        LinkageError erro = new LinkageError("falha de teste");
        when(servidor.renovar(any(), anyMap())).thenAnswer(chamada -> {
            servidorChamado.countDown();
            assertTrue(liberarServidor.await(5, TimeUnit.SECONDS));
            throw erro;
        });
        RenovarLicencaUseCase useCase = useCase(AGORA);
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> primeira = threads.submit(() -> useCase.executar(true));
            assertTrue(servidorChamado.await(5, TimeUnit.SECONDS));
            Future<Boolean> segunda = threads.submit(() -> useCase.executar(true));
            Thread.sleep(100);
            liberarServidor.countDown();

            // Quem executa recebe o próprio Error; quem esperou recebe a falha embrulhada, sem perder a causa.
            Throwable daPrimeira = assertThrows(java.util.concurrent.ExecutionException.class,
                    () -> primeira.get(5, TimeUnit.SECONDS)).getCause();
            Throwable daSegunda = assertThrows(java.util.concurrent.ExecutionException.class,
                    () -> segunda.get(5, TimeUnit.SECONDS)).getCause();
            assertSame(erro, daPrimeira);
            assertTrue(daSegunda instanceof java.util.concurrent.CompletionException);
            assertSame(erro, daSegunda.getCause());
        } finally {
            threads.shutdownNow();
        }
        verify(servidor, times(1)).renovar(any(), anyMap());
        verify(armazenamento, never()).salvar(any());
    }

    private RenovarLicencaUseCase useCase(Instant agora) {
        return new RenovarLicencaUseCase(armazenamento, identificacao, servidor, uso, suporte.service(),
                Clock.fixed(agora, ZoneOffset.UTC));
    }
}
