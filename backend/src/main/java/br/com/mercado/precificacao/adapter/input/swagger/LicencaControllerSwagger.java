package br.com.mercado.precificacao.adapter.input.swagger;

import br.com.mercado.precificacao.adapter.input.request.AtivarTesteRequest;
import br.com.mercado.precificacao.adapter.input.response.ApiErrorResponse;
import br.com.mercado.precificacao.adapter.input.response.LicencaStatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;

public interface LicencaControllerSwagger {
    @Operation(summary = "Consulta a situação da licença deste servidor",
            description = "Sempre liberado, mesmo com a licença bloqueada. Situações: ATIVA, NAO_ATIVADA, "
                    + "EXPIRADA, REVOGADA, RENOVACAO_PENDENTE, RELOGIO_INCONSISTENTE e INVALIDA. "
                    + "Somente ATIVA libera o restante da API; nas demais, toda rota /api/** responde "
                    + "403 LICENCA_INVALIDA.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Situação da licença")
    })
    ResponseEntity<LicencaStatusResponse> consultarStatus();

    @Operation(summary = "Ativa o período de teste de 30 dias",
            description = "Exige as credenciais de um administrador (perfil 3). O CNPJ (numérico ou "
                    + "alfanumérico, com ou sem máscara) e o e-mail são enviados ao servidor de licenças, que "
                    + "concede um único teste por CNPJ e por máquina. Ativar de novo na mesma máquina e com o "
                    + "mesmo CNPJ devolve o mesmo período, sem reiniciá-lo.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(examples = @ExampleObject(
                    value = "{\"cnpj\":\"11.222.333/0001-81\",\"email\":\"contato@mercado.com.br\","
                            + "\"administrador\":{\"username\":\"Carlos\",\"password\":\"senha\"}}")))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Licença ativada"),
            @ApiResponse(responseCode = "400", description = "CNPJ, e-mail ou credenciais ausentes/inválidos",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais do administrador inválidas",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário informado não é administrador",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409",
                    description = "LICENCA_RECUSADA: o CNPJ ou a máquina já utilizou o período de teste",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503",
                    description = "SERVIDOR_LICENCA_INDISPONIVEL ou banco indisponível",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ResponseEntity<LicencaStatusResponse> ativarTeste(@Valid AtivarTesteRequest request);

    @Operation(summary = "Confirma a licença agora no servidor de licenças",
            description = "Força a renovação que normalmente acontece sozinha a cada 6 horas. Use depois de "
                    + "um pagamento, extensão ou desbloqueio feito no painel. Sem licença ativada, apenas "
                    + "devolve a situação.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Situação da licença após a renovação"),
            @ApiResponse(responseCode = "409", description = "LICENCA_RECUSADA: instalação não encontrada",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "SERVIDOR_LICENCA_INDISPONIVEL",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ResponseEntity<LicencaStatusResponse> sincronizar();
}
