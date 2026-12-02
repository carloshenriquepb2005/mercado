package br.com.mercado.precificacao.adapter.input.mapper;

import br.com.mercado.precificacao.adapter.input.request.ConsultarHistoricoPessoalRequest;
import br.com.mercado.precificacao.adapter.input.request.ConsultarLogsAlteracaoRequest;
import br.com.mercado.precificacao.adapter.input.response.LogAlteracaoResponse;
import br.com.mercado.precificacao.adapter.input.response.PaginaLogsResponse;
import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.PaginaLogs;

public final class LogAlteracaoInputMapper {
    public ConsultaLogs toConsulta(ConsultarLogsAlteracaoRequest request) {
        return new ConsultaLogs(request.dataInicial(), request.horaInicial(), request.dataFinal(),
                request.horaFinal(), request.busca(), request.acao(), request.pagina(), request.tamanho());
    }

    public ConsultaLogs toConsulta(ConsultarHistoricoPessoalRequest request) {
        return new ConsultaLogs(request.dataInicial(), request.horaInicial(), request.dataFinal(),
                request.horaFinal(), request.busca(), request.acao(), request.pagina(), request.tamanho());
    }

    public PaginaLogsResponse toResponse(PaginaLogs pagina) {
        return new PaginaLogsResponse(pagina.itens().stream().map(this::toResponse).toList(),
                pagina.pagina(), pagina.tamanho(), pagina.totalElementos(), pagina.totalPaginas());
    }

    private LogAlteracaoResponse toResponse(LogAlteracao log) {
        return new LogAlteracaoResponse(log.id(), log.dataHora(), log.usuario(), log.tabela(),
                log.codigoProduto(), log.descricaoProduto(), log.acao().name(), log.campo(),
                log.valorAntigo(), log.valorNovo());
    }
}
