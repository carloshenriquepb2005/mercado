package br.com.mercado.precificacao.adapter.input.response;

import java.util.List;

public record PaginaLogsResponse(
        List<LogAlteracaoResponse> itens,
        int pagina,
        int tamanho,
        long totalElementos,
        int totalPaginas
) {
}
