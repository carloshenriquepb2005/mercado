package br.com.mercado.precificacao.port.output;

import br.com.mercado.precificacao.core.model.PerfilAcesso;

import java.util.List;

public interface ListarPerfisAcessoOutputPort {
    List<PerfilAcesso> listar();
}
