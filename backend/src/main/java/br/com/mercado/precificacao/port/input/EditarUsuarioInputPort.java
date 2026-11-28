package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.Usuario;

public interface EditarUsuarioInputPort {
    Usuario executar(String usernameAdministrador, String senhaAdministrador,
                     Long codigo, String senha, Integer perfil);
}
