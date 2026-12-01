package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.PaginaLogs;

public interface ConsultarHistoricoPessoalInputPort {
    /** Devolve somente as linhas de auditoria do próprio usuário autenticado (qualquer perfil). */
    PaginaLogs executar(String username, String password, Integer pagina, Integer tamanho);
}
