package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.entity.PerfilAcessoJpaEntity;
import br.com.mercado.precificacao.adapter.output.persistence.repository.PerfilAcessoJpaRepository;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PerfilAcessoPersistenceAdapterTest {
    @Test
    void deveConverterPerfisDoRepositorioNaOrdemRecebida() {
        PerfilAcessoJpaRepository repository = mock(PerfilAcessoJpaRepository.class);
        when(repository.findAllByOrderByIdAsc()).thenReturn(List.of(
                new PerfilAcessoJpaEntity(1, "Usuário"), new PerfilAcessoJpaEntity(3, "Administrador")));

        List<PerfilAcesso> perfis = new PerfilAcessoPersistenceAdapter(repository).listar();

        assertEquals(List.of(new PerfilAcesso(1, "Usuário"), new PerfilAcesso(3, "Administrador")), perfis);
    }
}
