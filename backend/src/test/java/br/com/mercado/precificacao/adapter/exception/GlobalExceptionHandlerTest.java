package br.com.mercado.precificacao.adapter.exception;

import br.com.mercado.precificacao.core.exception.DadosLicencaInvalidosException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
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

    @SuppressWarnings("unused")
    private void alvo(Long id) {
    }

    private record Alvo(@Positive(message = "O ID deve ser positivo.") Long id,
                        @NotNull(message = "O nome é obrigatório.") String nome) {
    }
}
