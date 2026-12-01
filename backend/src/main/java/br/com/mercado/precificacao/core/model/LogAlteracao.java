package br.com.mercado.precificacao.core.model;

import java.time.LocalDateTime;

/**
 * Uma linha de auditoria: um campo que mudou em uma operação bem-sucedida.
 *
 * @param id nulo antes de gravar
 */
public record LogAlteracao(
        Long id,
        LocalDateTime dataHora,
        String usuario,
        String tabela,
        String codigoProduto,
        String descricaoProduto,
        AcaoLog acao,
        String campo,
        String valorAntigo,
        String valorNovo
) {
}
