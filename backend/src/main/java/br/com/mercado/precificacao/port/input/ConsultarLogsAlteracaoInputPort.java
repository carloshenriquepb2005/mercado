package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.PaginaLogs;

public interface ConsultarLogsAlteracaoInputPort {
    PaginaLogs executar(String usernameAdministrador, String senhaAdministrador, ConsultaLogs consulta);
}
