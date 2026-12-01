package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.exception.GlobalExceptionHandler;
import br.com.mercado.precificacao.adapter.input.controller.ProdutoController;
import br.com.mercado.precificacao.adapter.input.mapper.ProdutoInputMapper;
import br.com.mercado.precificacao.adapter.input.request.AtualizarPrecoRequest;
import br.com.mercado.precificacao.core.exception.CodigoBarrasInvalidoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.port.input.AtualizarPrecoProdutoInputPort;
import br.com.mercado.precificacao.port.input.BuscarProdutoPorCodigoInputPort;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProdutoControllerTest {
    private static final String USUARIO = "\"usuario\":{\"username\":\"Maria\",\"password\":\"1234\"}";

    private BuscarProdutoPorCodigoInputPort buscar;
    private AtualizarPrecoProdutoInputPort atualizar;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        buscar = mock(BuscarProdutoPorCodigoInputPort.class);
        atualizar = mock(AtualizarPrecoProdutoInputPort.class);
        ProdutoController controller = new ProdutoController(buscar, atualizar, new ProdutoInputMapper());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getDeveRetornarProduto() throws Exception {
        when(buscar.executar("00123")).thenReturn(new Produto(1L, "00123", "Produto", "UN",
                new BigDecimal("9.50"), new BigDecimal("6.90"), "22021000", new BigDecimal("18.500")));
        mockMvc.perform(get("/api/produtos/00123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.codigoBarras").value("00123"))
                .andExpect(jsonPath("$.descricao").value("Produto"))
                .andExpect(jsonPath("$.unidade").value("UN"))
                .andExpect(jsonPath("$.precoVenda").value(9.50))
                .andExpect(jsonPath("$.precoCusto").value(6.90))
                .andExpect(jsonPath("$.codigoNcm").value("22021000"))
                .andExpect(jsonPath("$.estoqueAtual").value(18.500));
    }

    @Test
    void getDevePadronizar400E404SemDetalhesInternos() throws Exception {
        when(buscar.executar("ABC")).thenThrow(new CodigoBarrasInvalidoException());
        mockMvc.perform(get("/api/produtos/ABC"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.path").value("/api/produtos/ABC"))
                .andExpect(content().string(not(containsString("stackTrace"))))
                .andExpect(content().string(not(containsString("SELECT"))));

        when(buscar.executar("999")).thenThrow(new ProdutoNaoEncontradoException());
        mockMvc.perform(get("/api/produtos/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUTO_NAO_ENCONTRADO"));
    }

    @Test
    void patchDeveRetornar204EUsarIdECredenciaisDoUsuario() throws Exception {
        mockMvc.perform(patch("/api/produtos/15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novoPreco\":10.50," + USUARIO + "}"))
                .andExpect(status().isNoContent());
        verify(atualizar).executar("Maria", "1234", 15L, new BigDecimal("10.50"));
    }

    @Test
    void patchDeveRejeitarPrecosInvalidos() throws Exception {
        for (String body : new String[]{"{" + USUARIO + "}", "{\"novoPreco\":0," + USUARIO + "}",
                "{\"novoPreco\":-1," + USUARIO + "}", "{\"novoPreco\":1.001," + USUARIO + "}",
                "{\"novoPreco\":100000000," + USUARIO + "}"}) {
            mockMvc.perform(patch("/api/produtos/15")
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        }
        verify(atualizar, never()).executar(any(), any(), any(), any());
    }

    @Test
    void patchDeveRejeitarRequisicaoSemCredenciaisDoUsuario() throws Exception {
        mockMvc.perform(patch("/api/produtos/15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novoPreco\":10.50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
        verify(atualizar, never()).executar(any(), any(), any(), any());
    }

    @Test
    void patchDeveRetornar401SemExporASenhaQuandoCredenciaisForemInvalidas() throws Exception {
        doThrow(new CredenciaisInvalidasException()).when(atualizar).executar(any(), any(), any(), any());
        mockMvc.perform(patch("/api/produtos/15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novoPreco\":10.50," + USUARIO + "}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIAIS_INVALIDAS"))
                .andExpect(content().string(not(containsString("1234"))));
    }

    @Test
    void patchDeveRetornar404QuandoCasoDeUsoNaoEncontrar() throws Exception {
        doThrow(new ProdutoNaoEncontradoException()).when(atualizar).executar(any(), any(), any(), any());
        mockMvc.perform(patch("/api/produtos/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"novoPreco\":10.50," + USUARIO + "}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void validacaoDeMetodoDeveSerCompativelComInterfaceSwagger() throws Exception {
        ProdutoController controller = new ProdutoController(buscar, atualizar, new ProdutoInputMapper());
        Method buscarMethod = ProdutoController.class.getMethod("buscar", String.class);
        Method atualizarMethod = ProdutoController.class.getMethod(
                "atualizar", Long.class, AtualizarPrecoRequest.class);

        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = validatorFactory.getValidator();
            validator.forExecutables().validateParameters(controller, buscarMethod, new Object[]{"7898080640413"});

            var violations = validator.forExecutables().validateParameters(
                    controller, atualizarMethod, new Object[]{0L, new AtualizarPrecoRequest(null, null)});
            // id não positivo + preço obrigatório + credenciais obrigatórias
            assertEquals(3, violations.size());
        }
    }
}
