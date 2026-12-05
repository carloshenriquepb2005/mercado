package br.com.mercado.precificacao.port.output;

public interface IdentificacaoMaquinaOutputPort {
    /** Identificadores de hardware/sistema desta máquina, em texto bruto (o hash é feito no core). */
    String identificar();
}
