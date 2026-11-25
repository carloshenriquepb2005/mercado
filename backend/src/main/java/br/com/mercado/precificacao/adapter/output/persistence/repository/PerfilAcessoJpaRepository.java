package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.PerfilAcessoJpaEntity;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface PerfilAcessoJpaRepository extends Repository<PerfilAcessoJpaEntity, Integer> {
    List<PerfilAcessoJpaEntity> findAllByOrderByIdAsc();
}
