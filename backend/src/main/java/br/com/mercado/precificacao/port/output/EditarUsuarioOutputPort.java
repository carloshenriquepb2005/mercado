package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.Usuario;

import java.util.Optional;

public interface EditarUsuarioOutputPort {
    Optional<Usuario> buscarPorCodigo(Long codigo);

    /** {@code novaSenha} nula significa não gravar SENHA. Retorna false quando nenhuma linha foi encontrada. */
    boolean atualizar(Long codigo, String novaSenha, int perfil);
}
