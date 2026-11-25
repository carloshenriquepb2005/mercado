package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.port.input.ListarPerfisAcessoInputPort;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;

import java.util.List;

public final class ListarPerfisAcessoUseCase implements ListarPerfisAcessoInputPort {
    private final ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort;

    public ListarPerfisAcessoUseCase(ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort) {
        this.listarPerfisAcessoOutputPort = listarPerfisAcessoOutputPort;
    }

    @Override
    public List<PerfilAcesso> executar() {
        return listarPerfisAcessoOutputPort.listar();
    }
}
