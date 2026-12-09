package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.core.exception.LicencaRecusadaException;
import br.com.mercado.precificacao.core.exception.ServidorLicencaIndisponivelException;
import br.com.mercado.precificacao.core.model.SolicitacaoTeste;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ServidorLicencaHttpAdapterTest {
    private static final String URL = "https://licencas.exemplo.workers.dev";
    private MockRestServiceServer servidor;
    private ServidorLicencaHttpAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(URL);
        servidor = MockRestServiceServer.bindTo(builder).build();
        adapter = new ServidorLicencaHttpAdapter(builder.build(), "1.2.3");
    }

    @Test
    void deveAtivarOTesteEnviandoSomenteOHashDaMaquina() {
        servidor.expect(requestTo(URL + "/trial"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"cnpj\":\"11222333000181\",\"email\":\"a@b.com\","
                        + "\"fingerprintHash\":\"fp\",\"versaoApp\":\"1.2.3\"}", true))
                .andRespond(withSuccess("{\"token\":\"abc.def\"}", MediaType.APPLICATION_JSON));

        assertEquals("abc.def", adapter.ativarTeste(new SolicitacaoTeste("11222333000181", "a@b.com", "fp")));
        servidor.verify();
    }

    @Test
    void deveRenovar() {
        servidor.expect(requestTo(URL + "/renovar"))
                .andExpect(content().json("{\"fingerprintHash\":\"fp\",\"versaoApp\":\"1.2.3\"}", true))
                .andRespond(withSuccess("{\"token\":\"novo.token\"}", MediaType.APPLICATION_JSON));
        assertEquals("novo.token", adapter.renovar("fp", Map.of()));
    }

    @Test
    void deveRenovarEnviandoSomenteAsContagensDeLoginPorDia() {
        servidor.expect(requestTo(URL + "/renovar"))
                .andExpect(content().json("{\"fingerprintHash\":\"fp\",\"versaoApp\":\"1.2.3\","
                        + "\"logins\":{\"2026-12-02\":3,\"2026-12-03\":5}}", true))
                .andRespond(withSuccess("{\"token\":\"novo.token\"}", MediaType.APPLICATION_JSON));
        assertEquals("novo.token", adapter.renovar("fp",
                Map.of(LocalDate.of(2026, 12, 2), 3, LocalDate.of(2026, 12, 3), 5)));
        servidor.verify();
    }

    @Test
    void deveRepassarAMensagemDeRecusaDoServidor() {
        servidor.expect(requestTo(URL + "/trial")).andRespond(withStatus(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":\"TESTE_JA_UTILIZADO\",\"message\":\"Este CNPJ já utilizou o teste.\"}"));
        LicencaRecusadaException exception = assertThrows(LicencaRecusadaException.class,
                () -> adapter.ativarTeste(new SolicitacaoTeste("1", "a@b.com", "fp")));
        assertEquals("Este CNPJ já utilizou o teste.", exception.getMessage());
    }

    @Test
    void deveUsarMensagemPadraoQuandoARecusaNaoTemMensagem() {
        servidor.expect(requestTo(URL + "/renovar")).andRespond(withStatus(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON).body("{\"code\":\"NAO_ENCONTRADA\"}"));
        assertEquals("O servidor de licenças recusou o pedido.",
                assertThrows(LicencaRecusadaException.class, () -> adapter.renovar("fp", Map.of())).getMessage());

        servidor.reset();
        servidor.expect(requestTo(URL + "/renovar")).andRespond(withStatus(HttpStatus.FORBIDDEN).body("<html>"));
        assertEquals("O servidor de licenças recusou o pedido.",
                assertThrows(LicencaRecusadaException.class, () -> adapter.renovar("fp", Map.of())).getMessage());
    }

    @Test
    void deveConsiderarIndisponivelErroDoServidorFalhaDeRedeOuRespostaSemToken() {
        servidor.expect(requestTo(URL + "/renovar")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        assertThrows(ServidorLicencaIndisponivelException.class, () -> adapter.renovar("fp", Map.of()));

        for (String corpo : new String[]{"{}", "{\"token\":\"  \"}"}) {
            servidor.reset();
            servidor.expect(requestTo(URL + "/renovar")).andRespond(withSuccess(corpo, MediaType.APPLICATION_JSON));
            assertThrows(ServidorLicencaIndisponivelException.class, () -> adapter.renovar("fp", Map.of()));
        }

        servidor.reset();
        servidor.expect(requestTo(URL + "/renovar")).andRespond(withSuccess());
        assertThrows(ServidorLicencaIndisponivelException.class, () -> adapter.renovar("fp", Map.of()));

        servidor.reset();
        servidor.expect(requestTo(URL + "/renovar")).andRespond(withException(new IOException("sem rede")));
        assertThrows(ServidorLicencaIndisponivelException.class, () -> adapter.renovar("fp", Map.of()));
    }

    @Test
    void deveConsiderarIndisponivelSemUrlConfigurada() {
        ServidorLicencaHttpAdapter semUrl = new ServidorLicencaHttpAdapter(RestClient.builder(), "", "1.0.0");
        assertThrows(ServidorLicencaIndisponivelException.class, () -> semUrl.renovar("fp", Map.of()));
    }
}
