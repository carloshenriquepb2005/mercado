package br.com.mercado.precificacao.port.input;

import java.math.BigDecimal;

public interface AtualizarPrecoProdutoInputPort {
    /**
     * @param precoAnterior preço que o app exibia ao usuário; se informado e diferente do preço gravado, nada
     *                      é alterado (outra pessoa mudou o preço nesse meio tempo). Nulo dispensa a conferência.
     */
    void executar(String username, String password, Long produtoId, BigDecimal novoPreco, BigDecimal precoAnterior);
}
