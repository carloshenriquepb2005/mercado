package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.input.filter.AcessoLogFilter;
import br.com.mercado.precificacao.util.CapturaLog;
import br.com.mercado.precificacao.util.ContextoLog;
import ch.qos.logback.classic.Level;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AcessoLogFilterTest {
    private static final long SEM_LIMITE = 60_000;

    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void limparContexto() {
        MDC.clear();
    }

    @Test
    void deveRegistrarMetodoRotaStatusETempoEmInfo() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/produtos/7891234567895");

        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
            new AcessoLogFilter(SEM_LIMITE).doFilter(request, response, (req, res) -> response.setStatus(200));

            assertThat(captura.eventos()).singleElement().satisfies(evento -> {
                assertThat(evento.getLevel()).isEqualTo(Level.INFO);
                assertThat(evento.getFormattedMessage())
                        .matches("Requisição GET /api/produtos/7891234567895 -> 200 em \\d+ ms");
            });
        }
    }

    @Test
    void deveRegistrarOCodigoDoErroEOCodigoDoUsuarioSemONome() throws Exception {
        var request = new MockHttpServletRequest("PATCH", "/api/produtos/950");
        MDC.put(ContextoLog.USUARIO_CODIGO, "77");

        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
            new AcessoLogFilter(SEM_LIMITE).doFilter(request, response, (req, res) -> {
                request.setAttribute(ContextoLog.CODIGO_ERRO, "PRECO_ALTERADO");
                response.setStatus(409);
            });

            assertThat(captura.eventos()).singleElement().satisfies(evento -> {
                assertThat(evento.getLevel()).isEqualTo(Level.INFO);
                assertThat(evento.getFormattedMessage())
                        .matches("Requisição PATCH /api/produtos/950 -> 409 em \\d+ ms "
                                + "erro=PRECO_ALTERADO usuario=77");
            });
        }
    }

    @Test
    void naoDeveRegistrarQueryStringNemCorpoNemCabecalhos() throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setQueryString("senha=s3nh4&usuario=maria");
        request.setContent("{\"username\":\"maria\",\"password\":\"s3nh4\"}".getBytes());
        request.addHeader("Authorization", "Bearer segredo");

        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
            new AcessoLogFilter(SEM_LIMITE).doFilter(request, response, (req, res) -> response.setStatus(200));

            assertThat(captura.texto()).contains("POST /api/auth/login -> 200");
            assertThat(captura.texto()).doesNotContain("s3nh4", "maria", "segredo", "senha=");
        }
    }

    @Test
    void deveSubirParaWarnEmErroDoServidorEmCredenciaisELicencaRecusadas() throws Exception {
        for (int status : new int[] {500, 503, 401, 403}) {
            var request = new MockHttpServletRequest("POST", "/api/auth/login");
            var resposta = new MockHttpServletResponse();

            try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
                new AcessoLogFilter(SEM_LIMITE).doFilter(request, resposta, (req, res) -> resposta.setStatus(status));

                assertThat(captura.eventos()).singleElement()
                        .satisfies(evento -> assertThat(evento.getLevel()).as("status " + status)
                                .isEqualTo(Level.WARN));
            }
        }
    }

    @Test
    void deveManterInfoNosDemaisErrosDoCliente() throws Exception {
        for (int status : new int[] {400, 404, 409}) {
            var request = new MockHttpServletRequest("GET", "/api/produtos/1");
            var resposta = new MockHttpServletResponse();

            try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
                new AcessoLogFilter(SEM_LIMITE).doFilter(request, resposta, (req, res) -> resposta.setStatus(status));

                assertThat(captura.eventos()).singleElement()
                        .satisfies(evento -> assertThat(evento.getLevel()).as("status " + status)
                                .isEqualTo(Level.INFO));
            }
        }
    }

    @Test
    void deveMarcarARequisicaoLentaEmWarn() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/produtos/1");

        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
            // Limite 0: qualquer duração conta como lenta.
            new AcessoLogFilter(0).doFilter(request, response, (req, res) -> response.setStatus(200));

            assertThat(captura.eventos()).singleElement().satisfies(evento -> {
                assertThat(evento.getLevel()).isEqualTo(Level.WARN);
                assertThat(evento.getFormattedMessage()).endsWith(" [LENTA]");
            });
        }
    }

    @Test
    void deveRegistrarEPropagarAFalhaNaoTratada() {
        var request = new MockHttpServletRequest("POST", "/api/produtos/1/entrada-estoque");

        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
            assertThatThrownBy(() -> new AcessoLogFilter(SEM_LIMITE).doFilter(request, response, (req, res) -> {
                throw new ServletException("falha");
            })).isInstanceOf(ServletException.class);

            assertThat(captura.eventos()).singleElement().satisfies(evento -> {
                assertThat(evento.getLevel()).isEqualTo(Level.WARN);
                assertThat(evento.getFormattedMessage()).contains("-> 500").endsWith("(falha não tratada)");
            });
        }
    }

    @Test
    void preVooDoCorsDeveFicarEmDebug() throws Exception {
        var request = new MockHttpServletRequest("OPTIONS", "/api/produtos/1");

        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class, Level.DEBUG)) {
            new AcessoLogFilter(SEM_LIMITE).doFilter(request, response, (req, res) -> response.setStatus(200));

            assertThat(captura.eventos()).singleElement()
                    .satisfies(evento -> assertThat(evento.getLevel()).isEqualTo(Level.DEBUG));
        }
        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
            new AcessoLogFilter(SEM_LIMITE).doFilter(request, response, (req, res) -> response.setStatus(200));

            assertThat(captura.eventos()).isEmpty();
        }
    }

    @Test
    void naoDeveRegistrarRotasForaDaApi() throws Exception {
        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class, Level.DEBUG)) {
            new AcessoLogFilter(SEM_LIMITE).doFilter(new MockHttpServletRequest("GET", "/actuator/health"),
                    response, (req, res) -> response.setStatus(200));

            assertThat(captura.eventos()).isEmpty();
        }
    }

    @Test
    void deveLimitarOTamanhoDaRotaRegistrada() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/" + "x".repeat(500));

        try (CapturaLog captura = CapturaLog.de(AcessoLogFilter.class)) {
            new AcessoLogFilter(SEM_LIMITE).doFilter(request, response, (req, res) -> response.setStatus(404));

            assertThat(captura.texto()).contains("...").hasSizeLessThan(300);
        }
    }
}
