package br.com.mercado.precificacao.core.model;

import java.util.List;

public record PaginaLogs(
        List<LogAlteracao> itens,
        int pagina,
        int tamanho,
        long totalElementos,
        int totalPaginas
) {
}
