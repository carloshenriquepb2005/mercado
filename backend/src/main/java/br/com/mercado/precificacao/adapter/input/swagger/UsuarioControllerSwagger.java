package br.com.mercado.precificacao.adapter.input.swagger;

import br.com.mercado.precificacao.adapter.input.request.CadastrarUsuarioRequest;
import br.com.mercado.precificacao.adapter.input.response.ApiErrorResponse;
import br.com.mercado.precificacao.adapter.input.response.PerfilAcessoResponse;
import br.com.mercado.precificacao.adapter.input.response.UsuarioCadastradoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;

import java.util.List;

public interface UsuarioControllerSwagger {
    @Operation(summary = "Cadastra um novo usuário",
            description = "Exige as credenciais de um administrador (perfil 3), revalidadas a cada chamada. "
                    + "Grava somente NOME, SENHA e PERFIL em usuarios. A senha nunca é devolvida.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(examples = @ExampleObject(
                    value = "{\"nome\":\"Maria\",\"senha\":\"1234\",\"perfil\":2,"
                            + "\"administrador\":{\"username\":\"Carlos\",\"password\":\"senha\"}}")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuário cadastrado"),
            @ApiResponse(responseCode = "400", description = "Nome, senha ou perfil inválidos",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais do administrador inválidas",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário informado não é administrador",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe usuário com o mesmo nome",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    UsuarioCadastradoResponse cadastrar(@Valid CadastrarUsuarioRequest request);

    @Operation(summary = "Lista os perfis de acesso disponíveis para o cadastro",
            description = "Leitura da tabela perfil_acesso, ordenada por ID.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfis de acesso"),
            @ApiResponse(responseCode = "503", description = "Banco indisponível",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    List<PerfilAcessoResponse> listarPerfisAcesso();
}
