package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.Usuario;

import java.util.List;

public interface ListarUsuariosOutputPort {
    List<Usuario> listar();
}
