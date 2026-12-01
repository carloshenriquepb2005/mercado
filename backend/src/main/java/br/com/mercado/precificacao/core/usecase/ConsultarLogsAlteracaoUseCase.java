package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.PaginaLogs;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ConsultarLogsAlteracaoInputPort;
import br.com.mercado.precificacao.port.output.ConsultarLogsAlteracaoOutputPort;

public final class ConsultarLogsAlteracaoUseCase implements ConsultarLogsAlteracaoInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final ConsultarLogsAlteracaoOutputPort consultarLogsAlteracaoOutputPort;
    private final UsuarioService usuarioService;
    private final LogAlteracaoService logAlteracaoService;

    public ConsultarLogsAlteracaoUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                                         ConsultarLogsAlteracaoOutputPort consultarLogsAlteracaoOutputPort,
                                         UsuarioService usuarioService,
                                         LogAlteracaoService logAlteracaoService) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.consultarLogsAlteracaoOutputPort = consultarLogsAlteracaoOutputPort;
        this.usuarioService = usuarioService;
        this.logAlteracaoService = logAlteracaoService;
    }

    @Override
    public PaginaLogs executar(String usernameAdministrador, String senhaAdministrador, ConsultaLogs consulta) {
        Usuario administrador = autenticarUsuarioInputPort.executar(usernameAdministrador, senhaAdministrador);
        if (!usuarioService.ehAdministrador(administrador)) {
            throw new AcessoNegadoException();
        }
        return consultarLogsAlteracaoOutputPort.consultar(logAlteracaoService.montarFiltro(consulta));
    }
}
