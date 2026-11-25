package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.exception.UsuarioJaExisteException;
import br.com.mercado.precificacao.core.model.NovoUsuario;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.CadastrarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.CadastrarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;

public final class CadastrarUsuarioUseCase implements CadastrarUsuarioInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort;
    private final CadastrarUsuarioOutputPort cadastrarUsuarioOutputPort;
    private final UsuarioService usuarioService;

    public CadastrarUsuarioUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                                   ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort,
                                   CadastrarUsuarioOutputPort cadastrarUsuarioOutputPort,
                                   UsuarioService usuarioService) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.listarPerfisAcessoOutputPort = listarPerfisAcessoOutputPort;
        this.cadastrarUsuarioOutputPort = cadastrarUsuarioOutputPort;
        this.usuarioService = usuarioService;
    }

    @Override
    public Usuario executar(String usernameAdministrador, String senhaAdministrador,
                            String nome, String senha, Integer perfil) {
        Usuario administrador = autenticarUsuarioInputPort.executar(usernameAdministrador, senhaAdministrador);
        if (!usuarioService.ehAdministrador(administrador)) {
            throw new AcessoNegadoException();
        }

        String nomeValido = usuarioService.validarNome(nome);
        String senhaValida = usuarioService.validarSenha(senha);
        int perfilValido = usuarioService.validarPerfil(perfil);
        boolean perfilExiste = listarPerfisAcessoOutputPort.listar().stream()
                .anyMatch(perfilAcesso -> perfilAcesso.id() == perfilValido);
        if (!perfilExiste) {
            throw new UsuarioInvalidoException("O perfil informado não existe.");
        }

        if (cadastrarUsuarioOutputPort.existePorNome(nomeValido)) {
            throw new UsuarioJaExisteException();
        }
        return cadastrarUsuarioOutputPort.cadastrar(new NovoUsuario(nomeValido, senhaValida, perfilValido));
    }
}
