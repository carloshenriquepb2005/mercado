package br.com.mercado.precificacao.adapter.input.response;

import java.time.LocalDateTime;

public record LogAlteracaoResponse(
        Long id,
        LocalDateTime dataHora,
        String usuario,
        String tabela,
        String codigoProduto,
        String descricaoProduto,
        String acao,
        String campo,
        String valorAntigo,
        String valorNovo
) {
}
