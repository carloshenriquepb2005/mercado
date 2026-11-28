package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.exception.UsuarioNaoEncontradoException;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.EditarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.EditarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;

public final class EditarUsuarioUseCase implements EditarUsuarioInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort;
    private final EditarUsuarioOutputPort editarUsuarioOutputPort;
    private final UsuarioService usuarioService;

    public EditarUsuarioUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                                ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort,
                                EditarUsuarioOutputPort editarUsuarioOutputPort,
                                UsuarioService usuarioService) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.listarPerfisAcessoOutputPort = listarPerfisAcessoOutputPort;
        this.editarUsuarioOutputPort = editarUsuarioOutputPort;
        this.usuarioService = usuarioService;
    }

    @Override
    public Usuario executar(String usernameAdministrador, String senhaAdministrador,
                            Long codigo, String senha, Integer perfil) {
        Usuario administrador = autenticarUsuarioInputPort.executar(usernameAdministrador, senhaAdministrador);
        if (!usuarioService.ehAdministrador(administrador)) {
            throw new AcessoNegadoException();
        }
        if (codigo == null || codigo <= 0) {
            throw new UsuarioInvalidoException("O código do usuário deve ser positivo.");
        }

        Usuario alvo = editarUsuarioOutputPort.buscarPorCodigo(codigo)
                .orElseThrow(UsuarioNaoEncontradoException::new);
        int perfilValido = usuarioService.validarPerfil(perfil);
        usuarioService.validarPerfilExistente(perfilValido, listarPerfisAcessoOutputPort.listar());
        if (usuarioService.alteraProprioPerfil(administrador, alvo, perfilValido)) {
            throw new AcessoNegadoException("Você não pode alterar o próprio perfil.");
        }
        String novaSenha = usuarioService.validarSenhaEdicao(senha);

        if (!editarUsuarioOutputPort.atualizar(alvo.codigo(), novaSenha, perfilValido)) {
            throw new UsuarioNaoEncontradoException();
        }
        return new Usuario(alvo.codigo(), alvo.nome(), perfilValido);
    }
}
