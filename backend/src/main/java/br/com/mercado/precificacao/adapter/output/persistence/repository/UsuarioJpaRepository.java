package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.UsuarioJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioJpaRepository extends JpaRepository<UsuarioJpaEntity, Long> {
    Optional<UsuarioJpaEntity> findFirstByNomeAndSenha(String nome, String senha);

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
