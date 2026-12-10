package br.com.mercado.precificacao.adapter.exception;

import br.com.mercado.precificacao.core.exception.DadosLicencaInvalidosException;
import br.com.mercado.precificacao.core.exception.PrecoAlteradoException;
import br.com.mercado.precificacao.core.exception.ProdutoAmbiguoException;
import br.com.mercado.precificacao.core.model.Produto;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import static org.assertj.core.api.Assertions.assertThat;

/** O app exibe a mensagem dos erros 400 ao usuário: ela nunca pode trazer texto técnico do framework. */
class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/teste");

    @Test
    void deveDevolverAMensagemDaRegraDeNegocio() {
        var resposta = handler.handleBadRequest(
                new DadosLicencaInvalidosException("Informe um CNPJ válido."), request);

        assertThat(resposta.getStatusCode().value()).isEqualTo(400);
        assertThat(resposta.getBody().code()).isEqualTo("DADOS_INVALIDOS");
        assertThat(resposta.getBody().message()).isEqualTo("Informe um CNPJ válido.");
    }

    @Test
    void deveDevolverSomenteAMensagemDaRestricaoSemOCaminhoDoParametro() {
        ConstraintViolationException violacao;
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            violacao = new ConstraintViolationException(factory.getValidator().validate(new Alvo(0L, "ok")));
        }
        assertThat(violacao.getMessage()).startsWith("id: ");

        var resposta = handler.handleBadRequest(violacao, request);

        assertThat(resposta.getBody().message()).isEqualTo("O ID deve ser positivo.");
    }

    @Test
    void deveEsconderOTextoTecnicoDaConversaoDeParametro() throws Exception {
        MethodParameter parametro = new MethodParameter(
                GlobalExceptionHandlerTest.class.getDeclaredMethod("alvo", Long.class), 0);
        var conversao = new MethodArgumentTypeMismatchException(
                "abc", Long.class, "id", parametro, new NumberFormatException("For input string: \"abc\""));

        var resposta = handler.handleBadRequest(conversao, request);

        assertThat(resposta.getBody().message()).isEqualTo("Os dados informados são inválidos.");
    }

    @Test
    void deveUsarAMensagemPadraoQuandoAExcecaoNaoTemMensagem() {
        var resposta = handler.handleBadRequest(new IllegalArgumentException(), request);

        assertThat(resposta.getBody().message()).isEqualTo("Os dados informados são inválidos.");
    }

    @Test
    void deveDevolverOsCandidatosDoCodigoAmbiguo() {
        Produto produto = new Produto(5L, "789", "SUCO", "UN", new BigDecimal("9.50"), null, "2202", null);

        var resposta = handler.handleAmbiguousProduct(new ProdutoAmbiguoException(List.of(produto)), request);

        assertThat(resposta.getStatusCode().value()).isEqualTo(409);
        assertThat(resposta.getBody().code()).isEqualTo("PRODUTO_AMBIGUO");
        assertThat(resposta.getBody().path()).isEqualTo("/api/teste");
        assertThat(resposta.getBody().produtos()).singleElement().satisfies(candidato -> {
            assertThat(candidato.id()).isEqualTo(5L);
            assertThat(candidato.descricao()).isEqualTo("SUCO");
        });
    }

    @Test
    void deveDevolver409QuandoOPrecoMudou() {
        var resposta = handler.handlePriceChanged(new PrecoAlteradoException(), request);

        assertThat(resposta.getStatusCode().value()).isEqualTo(409);
        assertThat(resposta.getBody().code()).isEqualTo("PRECO_ALTERADO");
    }

    @Test
    void linhaBloqueadaDeveDevolver503ComMensagemPropria() {
        var resposta = handler.handleLocked(new CannotAcquireLockException("Lock wait timeout exceeded"), request);

        assertThat(resposta.getStatusCode().value()).isEqualTo(503);
        assertThat(resposta.getBody().code()).isEqualTo("REGISTRO_EM_USO");
        assertThat(resposta.getBody().message()).doesNotContain("Lock wait");
    }

    @Test
    void semConexaoComOBancoDeveDevolver503EmVezDe500() {
        var resposta = handler.handleDatabase(
                new CannotCreateTransactionException("Could not open JPA EntityManager"), request);

        assertThat(resposta.getStatusCode().value()).isEqualTo(503);
        assertThat(resposta.getBody().code()).isEqualTo("BANCO_INDISPONIVEL");
    }

    @Test
    void rotaMetodoOuTipoInvalidosNaoDevemVirarErroInterno() {
        assertThat(handler.handleNoResource(new NoResourceFoundException(HttpMethod.GET, "/api/x"), request)
                .getStatusCode().value()).isEqualTo(404);
        assertThat(handler.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("DELETE"), request)
                .getStatusCode().value()).isEqualTo(405);
        assertThat(handler.handleMediaTypeNotSupported(
                new HttpMediaTypeNotSupportedException(MediaType.TEXT_PLAIN, List.of(MediaType.APPLICATION_JSON)),
                request).getStatusCode().value()).isEqualTo(415);
    }

    @SuppressWarnings("unused")
    private void alvo(Long id) {
    }

    private record Alvo(@Positive(message = "O ID deve ser positivo.") Long id,
                        @NotNull(message = "O nome é obrigatório.") String nome) {
    }
}
