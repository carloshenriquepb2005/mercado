package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.EntradaEstoque;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface RegistrarEntradaEstoqueInputPort {
    EntradaEstoque executar(String username, String password, Long produtoId, BigDecimal quantidade,
                            BigDecimal precoCusto, LocalDate dataVencimento);
}
