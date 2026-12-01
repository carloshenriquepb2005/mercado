package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.LogAlteracao;

import java.util.List;

public interface RegistrarLogAlteracaoOutputPort {
    /** Somente INSERT em logs_alteracoes; participa da transação em andamento. */
    void registrar(List<LogAlteracao> logs);
}
