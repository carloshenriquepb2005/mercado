package br.com.mercado.precificacao.adapter.input.swagger;

import br.com.mercado.precificacao.adapter.input.request.AtualizarPrecoRequest;
import br.com.mercado.precificacao.adapter.input.response.ApiErrorResponse;
import br.com.mercado.precificacao.adapter.input.response.ProdutoAmbiguoResponse;
import br.com.mercado.precificacao.adapter.input.response.ProdutoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;

public interface ProdutoControllerSwagger {
    @Operation(summary = "Busca produto pelo código principal ou similar",
            description = "Primeiro pelo código principal; se nenhum produto o tiver, pelos produtos similares. "
                    + "Se o código levar a mais de um produto, responde 409 com os candidatos; o app repete a "
                    + "busca com produtoId para abrir o escolhido.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produto encontrado"),
            @ApiResponse(responseCode = "409", description = "Código ligado a mais de um produto (PRODUTO_AMBIGUO)",
                    content = @Content(schema = @Schema(implementation = ProdutoAmbiguoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Código inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produto não encontrado (ou produtoId fora dos candidatos)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ProdutoResponse buscar(String ean,
                           @Parameter(description = "ID do produto escolhido entre os candidatos de um 409")
                           Long produtoId);

    @Operation(summary = "Atualiza somente o preço de venda pelo ID do produto",
            description = "Exige as credenciais do usuário (qualquer perfil), revalidadas a cada chamada. "
                    + "Grava uma linha em logs_alteracoes (ALTERACAO_PRECO_APP) na mesma transação, "
                    + "exceto quando o novo preço é igual ao atual. precoAnterior é o preço exibido ao usuário: "
                    + "se o preço gravado for outro, nada é alterado e a resposta é 409 (PRECO_ALTERADO).")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(examples = @ExampleObject(
                    value = "{\"novoPreco\":10.50,\"precoAnterior\":9.90,\"usuario\":{\"username\":\"Maria\",\"password\":\"senha\"}}")))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Preço atualizado"),
            @ApiResponse(responseCode = "400", description = "ID ou preço inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais do usuário inválidas",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produto não encontrado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "O preço mudou desde que foi exibido (PRECO_ALTERADO)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Banco indisponível ou produto em uso",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ResponseEntity<Void> atualizar(
            @Positive(message = "O ID do produto deve ser positivo.") Long id,
            @Valid AtualizarPrecoRequest request);
}
