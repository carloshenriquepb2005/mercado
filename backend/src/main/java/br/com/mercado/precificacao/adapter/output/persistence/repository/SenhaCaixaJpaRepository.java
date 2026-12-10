package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.SenhaCaixaJpaEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface SenhaCaixaJpaRepository extends Repository<SenhaCaixaJpaEntity, Long> {
    /** Comparação binária: a senha do caixa diferencia maiúsculas, minúsculas e espaços (ver UsuarioJpaRepository). */
    @Query(value = """
            SELECT COUNT(*)
              FROM senha s
             WHERE BINARY s.SENHA_CAIXA = BINARY CONVERT(:senha USING latin1)
            """, nativeQuery = true)
    long contarPorSenhaExata(@Param("senha") String senha);
}
