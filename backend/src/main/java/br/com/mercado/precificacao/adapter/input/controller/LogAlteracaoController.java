package br.com.mercado.precificacao.adapter.input.controller;

import br.com.mercado.precificacao.adapter.input.mapper.LogAlteracaoInputMapper;
import br.com.mercado.precificacao.adapter.input.request.ConsultarHistoricoPessoalRequest;
import br.com.mercado.precificacao.adapter.input.request.ConsultarLogsAlteracaoRequest;
import br.com.mercado.precificacao.adapter.input.response.PaginaLogsResponse;
import br.com.mercado.precificacao.adapter.input.swagger.LogAlteracaoControllerSwagger;
import br.com.mercado.precificacao.port.input.ConsultarHistoricoPessoalInputPort;
import br.com.mercado.precificacao.port.input.ConsultarLogsAlteracaoInputPort;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/logs-alteracoes")
public class LogAlteracaoController implements LogAlteracaoControllerSwagger {
    private final ConsultarLogsAlteracaoInputPort consultarLogsInputPort;
    private final ConsultarHistoricoPessoalInputPort consultarHistoricoPessoalInputPort;
    private final LogAlteracaoInputMapper logAlteracaoInputMapper;

    public LogAlteracaoController(ConsultarLogsAlteracaoInputPort consultarLogsInputPort,
                                  ConsultarHistoricoPessoalInputPort consultarHistoricoPessoalInputPort,
                                  LogAlteracaoInputMapper logAlteracaoInputMapper) {
        this.consultarLogsInputPort = consultarLogsInputPort;
        this.consultarHistoricoPessoalInputPort = consultarHistoricoPessoalInputPort;
        this.logAlteracaoInputMapper = logAlteracaoInputMapper;
    }

    @Override
    @PostMapping("/consulta")
    public PaginaLogsResponse consultar(@Valid @RequestBody ConsultarLogsAlteracaoRequest request) {
        return logAlteracaoInputMapper.toResponse(consultarLogsInputPort.executar(
                request.administrador().username(), request.administrador().password(),
                logAlteracaoInputMapper.toConsulta(request)));
    }

    @Override
    @PostMapping("/meu-historico")
    public PaginaLogsResponse meuHistorico(@Valid @RequestBody ConsultarHistoricoPessoalRequest request) {
        return logAlteracaoInputMapper.toResponse(consultarHistoricoPessoalInputPort.executar(
                request.usuario().username(), request.usuario().password(),
                logAlteracaoInputMapper.toConsulta(request)));
    }
}
