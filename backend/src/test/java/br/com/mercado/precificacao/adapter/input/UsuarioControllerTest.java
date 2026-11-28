package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.exception.GlobalExceptionHandler;
import br.com.mercado.precificacao.adapter.input.controller.UsuarioController;
import br.com.mercado.precificacao.adapter.input.mapper.UsuarioInputMapper;
import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.exception.UsuarioJaExisteException;
import br.com.mercado.precificacao.core.exception.UsuarioNaoEncontradoException;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.port.input.CadastrarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.EditarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ListarPerfisAcessoInputPort;
import br.com.mercado.precificacao.port.input.ListarUsuariosInputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UsuarioControllerTest {
    private static final String ADMIN = "\"administrador\":{\"username\":\"Admin\",\"password\":\"segredo\"}";
    private static final String CORPO = "{\"nome\":\"Maria\",\"senha\":\"1234\",\"perfil\":2," + ADMIN + "}";
    private static final String CORPO_CONSULTA = "{" + ADMIN + "}";
    private static final String CORPO_EDICAO = "{\"senha\":\"nova\",\"perfil\":2," + ADMIN + "}";

    private CadastrarUsuarioInputPort cadastrar;
    private ListarPerfisAcessoInputPort listarPerfis;
    private ListarUsuariosInputPort listarUsuarios;
    private EditarUsuarioInputPort editar;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        cadastrar = mock(CadastrarUsuarioInputPort.class);
        listarPerfis = mock(ListarPerfisAcessoInputPort.class);
        listarUsuarios = mock(ListarUsuariosInputPort.class);
        editar = mock(EditarUsuarioInputPort.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UsuarioController(cadastrar, listarPerfis, listarUsuarios, editar,
                        new UsuarioInputMapper()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void deveRetornar201SemExporSenha() throws Exception {
        when(cadastrar.executar("Admin", "segredo", "Maria", "1234", 2))
                .thenReturn(new Usuario(60L, "MARIA", 2));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(60))
                .andExpect(jsonPath("$.nome").value("MARIA"))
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
    void deveRetornar401Para403E409NoCadastro() throws Exception {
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

    @Test
    void deveConsultarUsuariosSemExporSenha() throws Exception {
        when(listarUsuarios.executar("Admin", "segredo")).thenReturn(List.of(
                new Usuario(7L, "ANA", 2), new Usuario(1L, "ADMIN", 3)));

        mockMvc.perform(post("/api/usuarios/consulta").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO_CONSULTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].codigo").value(7))
                .andExpect(jsonPath("$[0].nome").value("ANA"))
                .andExpect(jsonPath("$[0].perfil").value(2))
                .andExpect(jsonPath("$[0].senha").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("segredo"))));
    }

    @Test
    void deveRetornar400SemAdministradorE401E403NaConsulta() throws Exception {
        mockMvc.perform(post("/api/usuarios/consulta").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));

        when(listarUsuarios.executar("Admin", "segredo"))
                .thenThrow(new CredenciaisInvalidasException())
                .thenThrow(new AcessoNegadoException());
        mockMvc.perform(post("/api/usuarios/consulta").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO_CONSULTA))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/usuarios/consulta").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO_CONSULTA))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveEditarUsuario() throws Exception {
        when(editar.executar("Admin", "segredo", 7L, "nova", 2)).thenReturn(new Usuario(7L, "ANA", 2));

        mockMvc.perform(patch("/api/usuarios/7").contentType(MediaType.APPLICATION_JSON).content(CORPO_EDICAO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(7))
                .andExpect(jsonPath("$.nome").value("ANA"))
                .andExpect(jsonPath("$.perfil").value(2))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("nova"))));
    }

    @Test
    void deveEditarSemInformarSenha() throws Exception {
        when(editar.executar("Admin", "segredo", 7L, null, 3)).thenReturn(new Usuario(7L, "ANA", 3));

        mockMvc.perform(patch("/api/usuarios/7").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfil\":3," + ADMIN + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value(3));
    }

    @Test
    void deveRetornarErrosDaEdicao() throws Exception {
        mockMvc.perform(patch("/api/usuarios/7").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"perfil\":2}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/usuarios/abc").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO_EDICAO))
                .andExpect(status().isBadRequest());

        when(editar.executar("Admin", "segredo", 7L, "nova", 2))
                .thenThrow(new CredenciaisInvalidasException())
                .thenThrow(new AcessoNegadoException("Você não pode alterar o próprio perfil."))
                .thenThrow(new UsuarioNaoEncontradoException())
                .thenThrow(new UsuarioInvalidoException("A senha é obrigatória."));

        mockMvc.perform(patch("/api/usuarios/7").contentType(MediaType.APPLICATION_JSON).content(CORPO_EDICAO))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/usuarios/7").contentType(MediaType.APPLICATION_JSON).content(CORPO_EDICAO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACESSO_NEGADO"))
                .andExpect(jsonPath("$.message").value("Você não pode alterar o próprio perfil."));
        mockMvc.perform(patch("/api/usuarios/7").contentType(MediaType.APPLICATION_JSON).content(CORPO_EDICAO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USUARIO_NAO_ENCONTRADO"));
        mockMvc.perform(patch("/api/usuarios/7").contentType(MediaType.APPLICATION_JSON).content(CORPO_EDICAO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DADOS_INVALIDOS"));
    }
}
