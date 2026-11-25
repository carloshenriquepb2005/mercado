package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.NovoUsuario;
import br.com.mercado.precificacao.core.model.Usuario;

public interface CadastrarUsuarioOutputPort {
    boolean existePorNome(String nome);

    Usuario cadastrar(NovoUsuario novoUsuario);
}
