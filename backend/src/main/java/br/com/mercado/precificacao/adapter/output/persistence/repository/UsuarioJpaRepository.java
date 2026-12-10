package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.UsuarioJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioJpaRepository extends JpaRepository<UsuarioJpaEntity, Long> {
    /**
     * Login. A collation do legado (latin1_swedish_ci) faria a senha valer sem diferenciar maiúsculas e
     * minúsculas e ignorando espaços no fim; a comparação binária (bytes em latin1) exige a senha exata.
     * O nome continua sem diferenciar maiúsculas (é gravado sempre em maiúsculas). SENHA não é selecionada.
     */
    @Query(value = """
            SELECT u.CODIGO AS codigo, u.NOME AS nome, u.PERFIL AS perfil
              FROM usuarios u
             WHERE u.NOME = :nome
               AND BINARY u.SENHA = BINARY CONVERT(:senha USING latin1)
             LIMIT 1
            """, nativeQuery = true)
    Optional<UsuarioResumo> buscarPorNomeESenhaExata(@Param("nome") String nome, @Param("senha") String senha);

    boolean existsByNomeIgnoreCase(String nome);

    /** Listagem sem SENHA (projeção fechada: só CODIGO, NOME e PERFIL entram no SELECT). */
    List<UsuarioResumo> findAllByOrderByNomeAsc();

    Optional<UsuarioResumo> findByCodigo(Long codigo);

    /** Edição sem nova senha: a coluna SENHA não participa do UPDATE. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update UsuarioJpaEntity u
               set u.perfil = :perfil
             where u.codigo = :codigo
            """)
    int atualizarPerfilPorCodigo(@Param("codigo") Long codigo, @Param("perfil") Integer perfil);

    /** Edição com nova senha informada pelo administrador. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update UsuarioJpaEntity u
               set u.senha = :senha,
                   u.perfil = :perfil
             where u.codigo = :codigo
            """)
    int atualizarSenhaEPerfilPorCodigo(@Param("codigo") Long codigo,
                                       @Param("senha") String senha,
                                       @Param("perfil") Integer perfil);
}
