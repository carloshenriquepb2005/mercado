package br.com.mercado.precificacao.port.input;

import java.math.BigDecimal;

public interface AtualizarPrecoProdutoInputPort {
    void executar(String username, String password, Long produtoId, BigDecimal novoPreco);
}
