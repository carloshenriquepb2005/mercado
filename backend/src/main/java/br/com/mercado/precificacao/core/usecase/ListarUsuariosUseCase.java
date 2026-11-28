package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ListarUsuariosInputPort;
import br.com.mercado.precificacao.port.output.ListarUsuariosOutputPort;

import java.util.List;

public final class ListarUsuariosUseCase implements ListarUsuariosInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final ListarUsuariosOutputPort listarUsuariosOutputPort;
    private final UsuarioService usuarioService;

    public ListarUsuariosUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                                 ListarUsuariosOutputPort listarUsuariosOutputPort,
                                 UsuarioService usuarioService) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.listarUsuariosOutputPort = listarUsuariosOutputPort;
        this.usuarioService = usuarioService;
    }

    @Override
    public List<Usuario> executar(String usernameAdministrador, String senhaAdministrador) {
        Usuario administrador = autenticarUsuarioInputPort.executar(usernameAdministrador, senhaAdministrador);
        if (!usuarioService.ehAdministrador(administrador)) {
            throw new AcessoNegadoException();
        }
        return listarUsuariosOutputPort.listar();
    }
}
