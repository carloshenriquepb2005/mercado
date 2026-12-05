package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.exception.GlobalExceptionHandler;
import br.com.mercado.precificacao.adapter.input.controller.ConfiguracaoController;
import br.com.mercado.precificacao.adapter.input.controller.LicencaController;
import br.com.mercado.precificacao.adapter.input.interceptor.LicencaInterceptor;
import br.com.mercado.precificacao.adapter.input.mapper.LicencaInputMapper;
import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.DadosLicencaInvalidosException;
import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.exception.LicencaRecusadaException;
import br.com.mercado.precificacao.core.exception.ServidorLicencaIndisponivelException;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.model.TipoLicenca;
import br.com.mercado.precificacao.port.input.AtivarTesteInputPort;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import br.com.mercado.precificacao.port.input.ExigirLicencaAtivaInputPort;
import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import br.com.mercado.precificacao.port.input.TestarConexaoServidorInputPort;
import br.com.mercado.precificacao.port.input.ValidarSenhaCaixaInputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LicencaControllerTest {
    private static final String CORPO = "{\"cnpj\":\"11.222.333/0001-81\",\"email\":\"a@b.com\","
            + "\"administrador\":{\"username\":\"Admin\",\"password\":\"segredo\"}}";
    private static final StatusLicenca ATIVA = new StatusLicenca(SituacaoLicenca.ATIVA, TipoLicenca.TESTE,
            "11222333000181", Instant.parse("2027-01-02T03:00:00Z"), 30L, Instant.parse("2026-12-10T03:00:00Z"),
            "Período de teste ativo.");

    private ConsultarStatusLicencaInputPort consultar;
    private AtivarTesteInputPort ativar;
    private RenovarLicencaInputPort renovar;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        consultar = mock(ConsultarStatusLicencaInputPort.class);
        ativar = mock(AtivarTesteInputPort.class);
        renovar = mock(RenovarLicencaInputPort.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new LicencaController(consultar, ativar, renovar, new LicencaInputMapper()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void deveInformarASituacaoSemCache() throws Exception {
        when(consultar.executar()).thenReturn(ATIVA);
        mockMvc.perform(get("/api/licenca/status"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.situacao").value("ATIVA"))
                .andExpect(jsonPath("$.ativa").value(true))
                .andExpect(jsonPath("$.tipo").value("TESTE"))
                .andExpect(jsonPath("$.cnpj").value("11222333000181"))
                .andExpect(jsonPath("$.diasRestantes").value(30))
                .andExpect(jsonPath("$.expiraEm").isNotEmpty())
                .andExpect(jsonPath("$.validoAte").isNotEmpty())
                .andExpect(jsonPath("$.mensagem").value("Período de teste ativo."));
    }

    @Test
    void deveInformarLicencaNaoAtivadaSemCamposVazios() throws Exception {
        when(consultar.executar()).thenReturn(new StatusLicenca(SituacaoLicenca.NAO_ATIVADA, null, null, null,
                null, null, "A licença deste servidor ainda não foi ativada."));
        mockMvc.perform(get("/api/licenca/status"))
                .andExpect(jsonPath("$.situacao").value("NAO_ATIVADA"))
                .andExpect(jsonPath("$.ativa").value(false))
                .andExpect(jsonPath("$.tipo").isEmpty())
                .andExpect(jsonPath("$.expiraEm").isEmpty());
    }

    @Test
    void deveAtivarOTesteComAsCredenciaisDoAdministrador() throws Exception {
        when(ativar.executar("Admin", "segredo", "11.222.333/0001-81", "a@b.com")).thenReturn(ATIVA);
        mockMvc.perform(post("/api/licenca/ativar-teste").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ATIVA"));
    }

    @Test
    void deveExigirAsCredenciaisDoAdministrador() throws Exception {
        mockMvc.perform(post("/api/licenca/ativar-teste").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cnpj\":\"11222333000181\",\"email\":\"a@b.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        verifyNoInteractions(ativar);
    }

    @Test
    void deveMapearAsFalhasDaAtivacao() throws Exception {
        when(ativar.executar("Admin", "segredo", "11.222.333/0001-81", "a@b.com"))
                .thenThrow(new DadosLicencaInvalidosException("Informe um CNPJ válido."))
                .thenThrow(new AcessoNegadoException("Somente administradores podem ativar a licença."))
                .thenThrow(new LicencaRecusadaException("Este CNPJ já utilizou o período de teste."))
                .thenThrow(new ServidorLicencaIndisponivelException());

        perform().andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Informe um CNPJ válido."));
        perform().andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACESSO_NEGADO"));
        perform().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LICENCA_RECUSADA"))
                .andExpect(jsonPath("$.message").value("Este CNPJ já utilizou o período de teste."));
        perform().andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVIDOR_LICENCA_INDISPONIVEL"));
    }

    @Test
    void deveSincronizarForcandoARenovacao() throws Exception {
        when(consultar.executar()).thenReturn(ATIVA);
        mockMvc.perform(post("/api/licenca/sincronizar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ATIVA"));
        verify(renovar).executar(true);
    }

    @Test
    void deveBloquearAApiPeloInterceptorCom403LicencaInvalida() throws Exception {
        ExigirLicencaAtivaInputPort exigir = mock(ExigirLicencaAtivaInputPort.class);
        TestarConexaoServidorInputPort testarConexao = mock(TestarConexaoServidorInputPort.class);
        MockMvc api = MockMvcBuilders
                .standaloneSetup(new ConfiguracaoController(testarConexao, mock(ValidarSenhaCaixaInputPort.class)))
                .addInterceptors(new LicencaInterceptor(exigir))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        api.perform(get("/api/configuracoes/conexao")).andExpect(status().isNoContent());
        verify(exigir).executar();

        doThrow(new LicencaInvalidaException(SituacaoLicenca.EXPIRADA, "O período de teste terminou."))
                .when(exigir).executar();
        api.perform(get("/api/configuracoes/conexao"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("LICENCA_INVALIDA"))
                .andExpect(jsonPath("$.message").value("O período de teste terminou."));
        verify(testarConexao).executar();
    }

    private org.springframework.test.web.servlet.ResultActions perform() throws Exception {
        return mockMvc.perform(post("/api/licenca/ativar-teste").contentType(MediaType.APPLICATION_JSON)
                .content(CORPO));
    }
}
