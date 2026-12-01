package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.LogAlteracaoJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface LogAlteracaoJpaRepository
        extends JpaRepository<LogAlteracaoJpaEntity, Long>, JpaSpecificationExecutor<LogAlteracaoJpaEntity> {
}
