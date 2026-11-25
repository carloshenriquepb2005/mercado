package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.Usuario;

public interface CadastrarUsuarioInputPort {
    Usuario executar(String usernameAdministrador, String senhaAdministrador,
                     String nome, String senha, Integer perfil);
}
