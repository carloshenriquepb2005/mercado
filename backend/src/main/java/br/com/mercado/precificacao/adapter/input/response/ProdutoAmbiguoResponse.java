package br.com.mercado.precificacao.adapter.input.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

/** Erro 409 PRODUTO_AMBIGUO: os mesmos campos de {@link ApiErrorResponse} mais os produtos candidatos. */
public record ProdutoAmbiguoResponse(
        OffsetDateTime timestamp,
        int status,
        String error,
        @Schema(example = "PRODUTO_AMBIGUO") String code,
        String message,
        String path,
        List<ProdutoResponse> produtos
) {
}
