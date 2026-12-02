package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.PaginaLogs;

public interface ConsultarHistoricoPessoalInputPort {
    /**
     * Devolve somente as linhas de auditoria do próprio usuário autenticado (qualquer perfil), com os mesmos
     * filtros da consulta do administrador (busca, ação e período com hora).
     */
    PaginaLogs executar(String username, String password, ConsultaLogs consulta);
}
