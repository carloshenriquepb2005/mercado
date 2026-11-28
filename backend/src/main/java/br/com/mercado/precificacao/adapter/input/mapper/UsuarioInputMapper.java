package br.com.mercado.precificacao.adapter.input.mapper;

import br.com.mercado.precificacao.adapter.input.response.PerfilAcessoResponse;
import br.com.mercado.precificacao.adapter.input.response.UsuarioResponse;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.core.model.Usuario;

public final class UsuarioInputMapper {
    public UsuarioResponse toResponse(Usuario usuario) {
        return new UsuarioResponse(usuario.codigo(), usuario.nome(), usuario.perfil());
    }

    public PerfilAcessoResponse toResponse(PerfilAcesso perfilAcesso) {
        return new PerfilAcessoResponse(perfilAcesso.id(), perfilAcesso.descricao());
    }
}
