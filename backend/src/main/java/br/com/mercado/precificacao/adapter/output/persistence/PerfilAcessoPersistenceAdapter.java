package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.repository.PerfilAcessoJpaRepository;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class PerfilAcessoPersistenceAdapter implements ListarPerfisAcessoOutputPort {
    private final PerfilAcessoJpaRepository repository;

    public PerfilAcessoPersistenceAdapter(PerfilAcessoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PerfilAcesso> listar() {
        return repository.findAllByOrderByIdAsc().stream()
                .map(entity -> new PerfilAcesso(entity.getId(), entity.getDescricao()))
                .toList();
    }
}
