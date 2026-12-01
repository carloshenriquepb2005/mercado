package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.FiltroLogs;
import br.com.mercado.precificacao.core.model.PaginaLogs;

public interface ConsultarLogsAlteracaoOutputPort {
    /** Ordenação: DATA_HORA e ID decrescentes. O filtro já chega normalizado. */
    PaginaLogs consultar(FiltroLogs filtro);
}
