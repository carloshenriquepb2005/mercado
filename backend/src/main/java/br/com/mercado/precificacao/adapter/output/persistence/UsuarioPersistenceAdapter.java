package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.entity.UsuarioJpaEntity;
import br.com.mercado.precificacao.adapter.output.persistence.repository.UsuarioJpaRepository;
import br.com.mercado.precificacao.core.model.NovoUsuario;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.port.output.BuscarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.CadastrarUsuarioOutputPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class UsuarioPersistenceAdapter implements BuscarUsuarioOutputPort, CadastrarUsuarioOutputPort {
    private static final Logger log = LoggerFactory.getLogger(UsuarioPersistenceAdapter.class);

    private final UsuarioJpaRepository repository;

    public UsuarioPersistenceAdapter(UsuarioJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Usuario> buscarPorNomeESenha(String nome, String senha) {
        return repository.findFirstByNomeAndSenha(nome, senha).map(UsuarioPersistenceAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existePorNome(String nome) {
        return repository.existsByNomeIgnoreCase(nome);
    }

    @Override
    @Transactional
    public Usuario cadastrar(NovoUsuario novoUsuario) {
        log.info("Tentativa de cadastro de usuário com perfil={}", novoUsuario.perfil());
        UsuarioJpaEntity salvo = repository.save(
                new UsuarioJpaEntity(null, novoUsuario.nome(), novoUsuario.senha(), novoUsuario.perfil()));
        log.info("Usuário cadastrado codigo={} perfil={}", salvo.getCodigo(), salvo.getPerfil());
        return toDomain(salvo);
    }

    private static Usuario toDomain(UsuarioJpaEntity entity) {
        return new Usuario(entity.getCodigo(), entity.getNome(), entity.getPerfil());
    }
}
