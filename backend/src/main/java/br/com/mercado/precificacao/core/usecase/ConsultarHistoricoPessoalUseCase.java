package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.PaginaLogs;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ConsultarHistoricoPessoalInputPort;
import br.com.mercado.precificacao.port.output.ConsultarLogsAlteracaoOutputPort;

public final class ConsultarHistoricoPessoalUseCase implements ConsultarHistoricoPessoalInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final ConsultarLogsAlteracaoOutputPort consultarLogsAlteracaoOutputPort;
    private final LogAlteracaoService logAlteracaoService;

    public ConsultarHistoricoPessoalUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                                            ConsultarLogsAlteracaoOutputPort consultarLogsAlteracaoOutputPort,
                                            LogAlteracaoService logAlteracaoService) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.consultarLogsAlteracaoOutputPort = consultarLogsAlteracaoOutputPort;
        this.logAlteracaoService = logAlteracaoService;
    }

    @Override
    public PaginaLogs executar(String username, String password, ConsultaLogs consulta) {
        Usuario usuario = autenticarUsuarioInputPort.executar(username, password);
        // O usuário do filtro vem sempre da autenticação, nunca da requisição: ninguém vê o histórico de outro.
        return consultarLogsAlteracaoOutputPort.consultar(
                logAlteracaoService.montarFiltroPessoal(usuario.nome(), consulta));
    }
}
