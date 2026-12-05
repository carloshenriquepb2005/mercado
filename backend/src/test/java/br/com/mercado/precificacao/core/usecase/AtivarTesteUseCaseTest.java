package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.DadosLicencaInvalidosException;
import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.SolicitacaoTeste;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LicencaTestSupport;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;
import br.com.mercado.precificacao.port.output.ServidorLicencaOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static br.com.mercado.precificacao.core.service.LicencaTestSupport.AGORA;
import static br.com.mercado.precificacao.core.service.LicencaTestSupport.CNPJ;
import static br.com.mercado.precificacao.core.service.LicencaTestSupport.MAQUINA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AtivarTesteUseCaseTest {
    private final LicencaTestSupport suporte = new LicencaTestSupport();
    private final AutenticarUsuarioInputPort autenticar = mock(AutenticarUsuarioInputPort.class);
    private final IdentificacaoMaquinaOutputPort identificacao = mock(IdentificacaoMaquinaOutputPort.class);
    private final ServidorLicencaOutputPort servidor = mock(ServidorLicencaOutputPort.class);
    private final ArmazenamentoLicencaOutputPort armazenamento = mock(ArmazenamentoLicencaOutputPort.class);
    private final AtivarTesteUseCase useCase = new AtivarTesteUseCase(autenticar, new UsuarioService(),
            suporte.service(), identificacao, servidor, armazenamento, Clock.fixed(AGORA, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(autenticar.executar("Admin", "segredo")).thenReturn(new Usuario(1L, "ADMIN", 3));
        when(identificacao.identificar()).thenReturn(MAQUINA);
        when(armazenamento.ler()).thenReturn(Optional.empty());
    }

    @Test
    void deveAtivarOTesteNoServidorEGravarOToken() {
        String token = suporte.tokenTeste();
        when(servidor.ativarTeste(new SolicitacaoTeste(CNPJ, "contato@mercado.com.br", suporte.fingerprint())))
                .thenReturn(token);

        StatusLicenca status = useCase.executar("Admin", "segredo", "11.222.333/0001-81", " Contato@Mercado.com.br ");

        assertEquals(SituacaoLicenca.ATIVA, status.situacao());
        assertEquals(29L, status.diasRestantes());
        verify(armazenamento).salvar(new LicencaArmazenada(token, AGORA));
    }

    @Test
    void deveManterOMaiorHorarioJaVistoAoReativar() {
        String token = suporte.tokenTeste();
        when(servidor.ativarTeste(any())).thenReturn(token);
        when(armazenamento.ler()).thenReturn(Optional.of(new LicencaArmazenada("antigo", AGORA.plusSeconds(60))));

        useCase.executar("Admin", "segredo", CNPJ, "contato@mercado.com.br");

        verify(armazenamento).salvar(new LicencaArmazenada(token, AGORA.plusSeconds(60)));
    }

    @Test
    void deveExigirAdministrador() {
        when(autenticar.executar("Maria", "1234")).thenReturn(new Usuario(2L, "MARIA", 2));
        AcessoNegadoException exception = assertThrows(AcessoNegadoException.class,
                () -> useCase.executar("Maria", "1234", CNPJ, "contato@mercado.com.br"));
        assertEquals("Somente administradores podem ativar a licença.", exception.getMessage());
        verifyNoInteractions(servidor);
    }

    @Test
    void deveValidarCnpjEEmailAntesDeChamarOServidor() {
        assertThrows(DadosLicencaInvalidosException.class,
                () -> useCase.executar("Admin", "segredo", "123", "contato@mercado.com.br"));
        assertThrows(DadosLicencaInvalidosException.class,
                () -> useCase.executar("Admin", "segredo", CNPJ, "invalido"));
        verifyNoInteractions(servidor);
    }

    @Test
    void naoDeveGravarTokenDeOutraMaquina() {
        when(servidor.ativarTeste(any())).thenReturn(suporte.token("TESTE", "ATIVA", AGORA, AGORA.plusSeconds(60),
                AGORA, AGORA.plusSeconds(60), "outra-maquina"));
        assertThrows(LicencaInvalidaException.class,
                () -> useCase.executar("Admin", "segredo", CNPJ, "contato@mercado.com.br"));
        verify(armazenamento, never()).salvar(any());
    }
}
