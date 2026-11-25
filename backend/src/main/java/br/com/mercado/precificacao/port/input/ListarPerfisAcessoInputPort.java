package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.PerfilAcesso;

import java.util.List;

public interface ListarPerfisAcessoInputPort {
    List<PerfilAcesso> executar();
}
