package br.com.mercado.precificacao.adapter.input.swagger;

import br.com.mercado.precificacao.adapter.input.request.ConsultarHistoricoPessoalRequest;
import br.com.mercado.precificacao.adapter.input.request.ConsultarLogsAlteracaoRequest;
import br.com.mercado.precificacao.adapter.input.response.ApiErrorResponse;
import br.com.mercado.precificacao.adapter.input.response.PaginaLogsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;

public interface LogAlteracaoControllerSwagger {
    @Operation(summary = "Consulta paginada dos logs de alterações de preço e estoque",
            description = "É um POST apenas para levar as credenciais do administrador (perfil 3) no corpo, "
                    + "revalidadas a cada chamada. Todos os filtros são opcionais. \"busca\" é um texto livre "
                    + "procurado (parcial, sem diferenciar maiúsculas) no usuário, no código do produto e na "
                    + "descrição do produto. O período aceita hora (HH:mm): a hora exige a data correspondente; "
                    + "sem hora inicial começa às 00:00 e sem hora final vai até o fim do dia final; com hora "
                    + "final, o minuto informado é incluído. Ordenação: data/hora decrescente. Página começa "
                    + "em 0; tamanho padrão 20, máximo 50. Somente leitura de logs_alteracoes.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(examples = @ExampleObject(
                    value = "{\"administrador\":{\"username\":\"Carlos\",\"password\":\"senha\"},"
                            + "\"busca\":\"maria\",\"acao\":\"ALTERACAO_PRECO_APP\","
                            + "\"dataInicial\":\"2026-11-01\",\"horaInicial\":\"08:00\","
                            + "\"dataFinal\":\"2026-11-30\",\"horaFinal\":\"18:30\","
                            + "\"pagina\":0,\"tamanho\":20}")))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de logs"),
            @ApiResponse(responseCode = "400", description = "Filtros ou paginação inválidos",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais do administrador inválidas",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Usuário informado não é administrador",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    PaginaLogsResponse consultar(@Valid ConsultarLogsAlteracaoRequest request);

    @Operation(summary = "Histórico pessoal de alterações do usuário autenticado",
            description = "Devolve somente as alterações feitas pelo próprio usuário, de qualquer perfil. "
                    + "É um POST apenas para levar as credenciais no corpo, revalidadas a cada chamada. "
                    + "Não há filtro por usuário: o nome vem da autenticação, nunca da requisição. "
                    + "Aceita os mesmos filtros opcionais da consulta do administrador, com as mesmas regras: "
                    + "\"busca\" (parcial, no código e na descrição do produto), \"acao\" e período com data e "
                    + "hora (a hora exige a data). Ordenação: data/hora decrescente. Página começa em 0; "
                    + "tamanho padrão 20, máximo 50. Somente leitura de logs_alteracoes.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(examples = @ExampleObject(
                    value = "{\"usuario\":{\"username\":\"Maria\",\"password\":\"1234\"},"
                            + "\"busca\":\"refri\",\"acao\":\"ENTRADA_ESTOQUE_APP\","
                            + "\"dataInicial\":\"2026-11-01\",\"dataFinal\":\"2026-11-30\","
                            + "\"pagina\":0,\"tamanho\":20}")))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página do histórico do usuário"),
            @ApiResponse(responseCode = "400", description = "Credenciais ausentes, filtros ou paginação inválidos",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais do usuário inválidas",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    PaginaLogsResponse meuHistorico(@Valid ConsultarHistoricoPessoalRequest request);
}
