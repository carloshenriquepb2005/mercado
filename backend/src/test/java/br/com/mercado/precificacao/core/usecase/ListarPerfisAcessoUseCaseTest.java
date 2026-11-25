package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ListarPerfisAcessoUseCaseTest {
    @Test
    void deveListarOsPerfisDaPorta() {
        ListarPerfisAcessoOutputPort porta = mock(ListarPerfisAcessoOutputPort.class);
        List<PerfilAcesso> perfis = List.of(new PerfilAcesso(1, "Usuário"), new PerfilAcesso(3, "Admin"));
        when(porta.listar()).thenReturn(perfis);

        assertThat(new ListarPerfisAcessoUseCase(porta).executar()).isEqualTo(perfis);
    }
}
