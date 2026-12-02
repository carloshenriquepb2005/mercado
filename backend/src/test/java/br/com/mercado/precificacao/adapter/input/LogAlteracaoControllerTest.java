package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.exception.GlobalExceptionHandler;
import br.com.mercado.precificacao.adapter.input.controller.LogAlteracaoController;
import br.com.mercado.precificacao.adapter.input.mapper.LogAlteracaoInputMapper;
import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.PaginaLogs;
import br.com.mercado.precificacao.port.input.ConsultarHistoricoPessoalInputPort;
import br.com.mercado.precificacao.port.input.ConsultarLogsAlteracaoInputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LogAlteracaoControllerTest {
    private static final String URL = "/api/logs-alteracoes/consulta";
    private static final String ADMIN = "\"administrador\":{\"username\":\"Admin\",\"password\":\"segredo\"}";

    private static final String URL_HISTORICO = "/api/logs-alteracoes/meu-historico";
    private static final String USUARIO = "\"usuario\":{\"username\":\"Maria\",\"password\":\"1234\"}";

    private ConsultarLogsAlteracaoInputPort consultar;
    private ConsultarHistoricoPessoalInputPort historico;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        consultar = mock(ConsultarLogsAlteracaoInputPort.class);
        historico = mock(ConsultarHistoricoPessoalInputPort.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new LogAlteracaoController(consultar, historico, new LogAlteracaoInputMapper()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void historicoDeveRetornarSomenteOQueOCasoDeUsoDevolveEPassarCredenciaisEPaginacao() throws Exception {
        // Arrange
        LogAlteracao log = new LogAlteracao(10L, LocalDateTime.of(2026, 11, 30, 10, 15, 30), "MARIA",
                "produtos", "7890000000001", "Refrigerante 2L", AcaoLog.ENTRADA_ESTOQUE_APP,
                "ESTOQUE_ATUAL", "18.500", "31.000");
        when(historico.executar("Maria", "1234", new ConsultaLogs(LocalDate.of(2026, 11, 1), LocalTime.of(8, 0),
                LocalDate.of(2026, 11, 30), LocalTime.of(18, 30), "refri", AcaoLog.ENTRADA_ESTOQUE_APP, 1, 20)))
                .thenReturn(new PaginaLogs(List.of(log), 1, 20, 21, 2));

        // Act / Assert
        mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON)
                        .content("{" + USUARIO + ",\"dataInicial\":\"2026-11-01\",\"horaInicial\":\"08:00\","
                                + "\"dataFinal\":\"2026-11-30\",\"horaFinal\":\"18:30\",\"busca\":\"refri\","
                                + "\"acao\":\"ENTRADA_ESTOQUE_APP\",\"pagina\":1,\"tamanho\":20}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.itens[0].usuario").value("MARIA"))
                .andExpect(jsonPath("$.itens[0].acao").value("ENTRADA_ESTOQUE_APP"))
                .andExpect(jsonPath("$.itens[0].campo").value("ESTOQUE_ATUAL"))
                .andExpect(jsonPath("$.itens[0].valorAntigo").value("18.500"))
                .andExpect(jsonPath("$.itens[0].valorNovo").value("31.000"))
                .andExpect(content().string(not(containsString("1234"))));
    }

    @Test
    void historicoDeveAceitarCorpoSomenteComCredenciais() throws Exception {
        // Arrange
        when(historico.executar("Maria", "1234", new ConsultaLogs(null, null, null, null, null, null, null, null)))
                .thenReturn(new PaginaLogs(List.of(), 0, 20, 0, 0));

        // Act / Assert
        mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON).content("{" + USUARIO + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens").isEmpty());
    }

    @Test
    void historicoNaoTemCampoParaEscolherOutroUsuario() throws Exception {
        // Arrange: campos desconhecidos (como um nome de outro usuário) são ignorados; o filtro de usuário só
        // existe no caso de uso, a partir da autenticação
        ConsultaLogs esperado = new ConsultaLogs(null, null, null, null, null, null, 0, 20);
        when(historico.executar("Maria", "1234", esperado)).thenReturn(new PaginaLogs(List.of(), 0, 20, 0, 0));

        // Act
        mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON)
                        .content("{" + USUARIO + ",\"usuario_filtro\":\"OUTRO\",\"codigoProduto\":\"123\","
                                + "\"pagina\":0,\"tamanho\":20}"))
                .andExpect(status().isOk());

        // Assert
        verify(historico).executar("Maria", "1234", esperado);
    }

    @Test
    void historicoDeveRejeitarFiltrosEmFormatoInvalidoCom400() throws Exception {
        for (String body : new String[]{"{" + USUARIO + ",\"acao\":\"OUTRA\"}",
                "{" + USUARIO + ",\"dataInicial\":\"30/11/2026\"}",
                "{" + USUARIO + ",\"dataInicial\":\"2026-11-30\",\"horaInicial\":\"8h\"}"}) {
            mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        }
        verify(historico, never()).executar(any(), any(), any());
    }

    @Test
    void historicoDeveRejeitarCorpoSemCredenciaisOuInvalidoCom400() throws Exception {
        for (String body : new String[]{"{}", "{\"pagina\":0}", "nao-e-json"}) {
            mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        }
        verify(historico, never()).executar(any(), any(), any());
    }

    @Test
    void historicoDeveRetornar401SemExporASenha() throws Exception {
        // Arrange
        when(historico.executar(any(), any(), any())).thenThrow(new CredenciaisInvalidasException());

        // Act / Assert
        mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON).content("{" + USUARIO + "}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIAIS_INVALIDAS"))
                .andExpect(content().string(not(containsString("1234"))));
    }

    @Test
    void historicoDeveRetornar400QuandoPaginacaoForInvalida() throws Exception {
        // Arrange
        when(historico.executar(any(), any(), any()))
                .thenThrow(new IllegalArgumentException("O tamanho da página deve estar entre 1 e 50."));

        // Act / Assert
        mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON)
                        .content("{" + USUARIO + ",\"tamanho\":500}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
    }

    @Test
    void historicoDeveRetornar503QuandoBancoIndisponivel() throws Exception {
        // Arrange
        when(historico.executar(any(), any(), any()))
                .thenThrow(new DataAccessResourceFailureException("jdbc://segredo"));

        // Act / Assert
        mockMvc.perform(post(URL_HISTORICO).contentType(MediaType.APPLICATION_JSON).content("{" + USUARIO + "}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("BANCO_INDISPONIVEL"))
                .andExpect(content().string(not(containsString("segredo"))));
    }

    @Test
    void deveRetornarPaginaMapeadaEPassarFiltrosAoCasoDeUso() throws Exception {
        // Arrange
        LogAlteracao log = new LogAlteracao(33661L, LocalDateTime.of(2026, 11, 30, 10, 15, 30), "MARIA",
                "produtos", "7891234567890", "Refrigerante 2L", AcaoLog.ALTERACAO_PRECO_APP,
                "PRECO_UNITARIO", "9.50", "10.50");
        ConsultaLogs esperado = new ConsultaLogs(LocalDate.of(2026, 11, 1), LocalTime.of(8, 0),
                LocalDate.of(2026, 11, 30), LocalTime.of(18, 30), "maria",
                AcaoLog.ALTERACAO_PRECO_APP, 1, 20);
        when(consultar.executar("Admin", "segredo", esperado))
                .thenReturn(new PaginaLogs(List.of(log), 1, 20, 21, 2));

        // Act / Assert
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{" + ADMIN
                        + ",\"dataInicial\":\"2026-11-01\",\"horaInicial\":\"08:00\","
                        + "\"dataFinal\":\"2026-11-30\",\"horaFinal\":\"18:30\",\"busca\":\"maria\","
                        + "\"acao\":\"ALTERACAO_PRECO_APP\",\"pagina\":1,\"tamanho\":20}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalElementos").value(21))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.itens[0].id").value(33661))
                .andExpect(jsonPath("$.itens[0].usuario").value("MARIA"))
                .andExpect(jsonPath("$.itens[0].tabela").value("produtos"))
                .andExpect(jsonPath("$.itens[0].codigoProduto").value("7891234567890"))
                .andExpect(jsonPath("$.itens[0].descricaoProduto").value("Refrigerante 2L"))
                .andExpect(jsonPath("$.itens[0].acao").value("ALTERACAO_PRECO_APP"))
                .andExpect(jsonPath("$.itens[0].campo").value("PRECO_UNITARIO"))
                .andExpect(jsonPath("$.itens[0].valorAntigo").value("9.50"))
                .andExpect(jsonPath("$.itens[0].valorNovo").value("10.50"))
                .andExpect(jsonPath("$.itens[0].dataHora").exists())
                .andExpect(content().string(not(containsString("segredo"))));
    }

    @Test
    void deveAceitarConsultaSomenteComCredenciais() throws Exception {
        // Arrange
        when(consultar.executar("Admin", "segredo",
                new ConsultaLogs(null, null, null, null, null, null, null, null)))
                .thenReturn(new PaginaLogs(List.of(), 0, 20, 0, 0));

        // Act / Assert
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{" + ADMIN + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens").isEmpty());
    }

    @Test
    void deveRejeitarCorpoSemCredenciaisOuInvalidoCom400() throws Exception {
        for (String body : new String[]{"{}", "{\"pagina\":0}", "{" + ADMIN + ",\"acao\":\"OUTRA\"}",
                "{" + ADMIN + ",\"dataInicial\":\"30/11/2026\"}",
                "{" + ADMIN + ",\"dataInicial\":\"2026-11-30\",\"horaInicial\":\"8h\"}", "nao-e-json"}) {
            mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        }
        verify(consultar, never()).executar(any(), any(), any());
    }

    @Test
    void deveRetornar400QuandoPaginacaoOuPeriodoForemInvalidos() throws Exception {
        // Arrange
        when(consultar.executar(any(), any(), any()))
                .thenThrow(new IllegalArgumentException("O tamanho da página deve estar entre 1 e 50."));

        // Act / Assert
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{" + ADMIN + ",\"tamanho\":500}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
    }

    @Test
    void deveRetornar401QuandoCredenciaisInvalidas() throws Exception {
        // Arrange
        when(consultar.executar(any(), any(), any())).thenThrow(new CredenciaisInvalidasException());

        // Act / Assert
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{" + ADMIN + "}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIAIS_INVALIDAS"));
    }

    @Test
    void deveRetornar403QuandoNaoForAdministrador() throws Exception {
        // Arrange
        when(consultar.executar(any(), any(), any())).thenThrow(new AcessoNegadoException());

        // Act / Assert
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{" + ADMIN + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACESSO_NEGADO"));
    }

    @Test
    void deveRetornar503QuandoBancoIndisponivel() throws Exception {
        // Arrange
        when(consultar.executar(any(), any(), any()))
                .thenThrow(new DataAccessResourceFailureException("jdbc://segredo"));

        // Act / Assert
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{" + ADMIN + "}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("BANCO_INDISPONIVEL"))
                .andExpect(content().string(not(containsString("segredo"))));
    }
}
