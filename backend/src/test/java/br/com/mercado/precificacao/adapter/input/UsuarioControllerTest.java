package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.exception.GlobalExceptionHandler;
import br.com.mercado.precificacao.adapter.input.controller.UsuarioController;
import br.com.mercado.precificacao.adapter.input.mapper.UsuarioInputMapper;
import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.exception.UsuarioJaExisteException;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.port.input.CadastrarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ListarPerfisAcessoInputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UsuarioControllerTest {
    private static final String CORPO = "{\"nome\":\"Maria\",\"senha\":\"1234\",\"perfil\":2,"
            + "\"administrador\":{\"username\":\"Admin\",\"password\":\"segredo\"}}";

    private CadastrarUsuarioInputPort cadastrar;
    private ListarPerfisAcessoInputPort listarPerfis;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        cadastrar = mock(CadastrarUsuarioInputPort.class);
        listarPerfis = mock(ListarPerfisAcessoInputPort.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UsuarioController(cadastrar, listarPerfis, new UsuarioInputMapper()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void deveRetornar201SemExporSenha() throws Exception {
        when(cadastrar.executar("Admin", "segredo", "Maria", "1234", 2))
                .thenReturn(new Usuario(60L, "Maria", 2));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(60))
                .andExpect(jsonPath("$.nome").value("Maria"))
                .andExpect(jsonPath("$.perfil").value(2))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("1234"))));
    }

    @Test
    void deveRetornar400QuandoNaoInformarAdministradorOuCorpoInvalido() throws Exception {
        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria\",\"senha\":\"1234\",\"perfil\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content("{invalido"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400ParaUsuarioInvalido() throws Exception {
        when(cadastrar.executar("Admin", "segredo", "Maria", "1234", 2))
                .thenThrow(new UsuarioInvalidoException("O nome é obrigatório."));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
    }

    @Test
    void deveRetornar401Para403E409() throws Exception {
        when(cadastrar.executar("Admin", "segredo", "Maria", "1234", 2))
                .thenThrow(new CredenciaisInvalidasException())
                .thenThrow(new AcessoNegadoException())
                .thenThrow(new UsuarioJaExisteException());

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIAIS_INVALIDAS"));
        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACESSO_NEGADO"));
        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USUARIO_JA_EXISTE"));
    }

    @Test
    void deveListarPerfisDeAcesso() throws Exception {
        when(listarPerfis.executar()).thenReturn(List.of(
                new PerfilAcesso(1, "Usuário"), new PerfilAcesso(3, "Administrador")));

        mockMvc.perform(get("/api/usuarios/perfis-acesso"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[1].descricao").value("Administrador"));
    }
}
