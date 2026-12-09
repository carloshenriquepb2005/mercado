package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.exception.GlobalExceptionHandler;
import br.com.mercado.precificacao.adapter.input.controller.AuthController;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.RegistrarLoginInputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {
    private AutenticarUsuarioInputPort autenticar;
    private RegistrarLoginInputPort registrarLogin;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        autenticar = mock(AutenticarUsuarioInputPort.class);
        registrarLogin = mock(RegistrarLoginInputPort.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(autenticar, registrarLogin))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void deveRetornarUsuarioAutenticado() throws Exception {
        when(autenticar.executar("carlos", "123"))
                .thenReturn(new Usuario(7L, "Carlos", 2));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"carlos\",\"password\":\"123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(7))
                .andExpect(jsonPath("$.username").value("Carlos"))
                .andExpect(jsonPath("$.displayName").value("Carlos"))
                .andExpect(jsonPath("$.perfil").value(2));
        verify(registrarLogin).executar();
    }

    @Test
    void deveRetornar400ParaCamposVaziosE401ParaCredenciaisInvalidas() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());

        when(autenticar.executar("carlos", "errada")).thenThrow(new CredenciaisInvalidasException());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"carlos\",\"password\":\"errada\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIAIS_INVALIDAS"));
        verifyNoInteractions(registrarLogin);
    }
}
