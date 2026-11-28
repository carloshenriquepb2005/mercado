package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.Usuario;

import java.util.List;

public interface ListarUsuariosInputPort {
    List<Usuario> executar(String usernameAdministrador, String senhaAdministrador);
}
