package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.input.filter.RequestIdFilter;
import br.com.mercado.precificacao.util.ContextoLog;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestIdFilterTest {
    private final RequestIdFilter filtro = new RequestIdFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/produtos/1");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void deveDisponibilizarOIdNoLogDuranteARequisicaoEDevolverNoCabecalho() throws Exception {
        // Arrange
        AtomicReference<String> durante = new AtomicReference<>();

        // Act
        filtro.doFilter(request, response, (req, res) -> durante.set(MDC.get(RequestIdFilter.CHAVE_MDC)));

        // Assert
        assertThat(durante.get()).matches("[0-9a-f]{8}");
        assertThat(response.getHeader(RequestIdFilter.CABECALHO)).isEqualTo(durante.get());
        assertThat(MDC.get(RequestIdFilter.CHAVE_MDC)).isNull();
    }

    @Test
    void deveLimparOCodigoDoUsuarioParaNaoVazarParaAProximaRequisicaoDaThread() throws Exception {
        filtro.doFilter(request, response, (req, res) -> MDC.put(ContextoLog.USUARIO_CODIGO, "77"));

        assertThat(MDC.get(ContextoLog.USUARIO_CODIGO)).isNull();
    }

    @Test
    void deveIgnorarIdentificadorEnviadoPeloCliente() throws Exception {
        request.addHeader(RequestIdFilter.CABECALHO, "forjado\nERROR falso");
        AtomicReference<String> durante = new AtomicReference<>();

        filtro.doFilter(request, response, (req, res) -> durante.set(MDC.get(RequestIdFilter.CHAVE_MDC)));

        assertThat(durante.get()).matches("[0-9a-f]{8}");
        assertThat(response.getHeader(RequestIdFilter.CABECALHO)).doesNotContain("forjado");
    }

    @Test
    void deveGerarUmIdDiferenteACadaRequisicao() throws Exception {
        AtomicReference<String> primeiro = new AtomicReference<>();
        AtomicReference<String> segundo = new AtomicReference<>();

        filtro.doFilter(request, response, (req, res) -> primeiro.set(MDC.get(RequestIdFilter.CHAVE_MDC)));
        filtro.doFilter(new MockHttpServletRequest("GET", "/api/x"), new MockHttpServletResponse(),
                (req, res) -> segundo.set(MDC.get(RequestIdFilter.CHAVE_MDC)));

        assertThat(primeiro.get()).isNotEqualTo(segundo.get());
    }

    @Test
    void deveLimparOIdMesmoQuandoARequisicaoFalha() {
        assertThatThrownBy(() -> filtro.doFilter(request, response, (req, res) -> {
            throw new ServletException("falha");
        })).isInstanceOf(ServletException.class);

        assertThat(MDC.get(RequestIdFilter.CHAVE_MDC)).isNull();
    }

    @Test
    void naoDevePropagarIOException() {
        assertThatThrownBy(() -> filtro.doFilter(request, response, (req, res) -> {
            throw new IOException("rede");
        })).isInstanceOf(IOException.class);
        assertThat(MDC.get(RequestIdFilter.CHAVE_MDC)).isNull();
    }
}
