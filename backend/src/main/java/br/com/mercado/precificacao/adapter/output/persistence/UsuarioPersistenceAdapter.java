package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.entity.UsuarioJpaEntity;
import br.com.mercado.precificacao.adapter.output.persistence.repository.UsuarioJpaRepository;
import br.com.mercado.precificacao.adapter.output.persistence.repository.UsuarioResumo;
import br.com.mercado.precificacao.core.model.NovoUsuario;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.port.output.BuscarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.CadastrarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.EditarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.ListarUsuariosOutputPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
public class UsuarioPersistenceAdapter implements BuscarUsuarioOutputPort, CadastrarUsuarioOutputPort,
        ListarUsuariosOutputPort, EditarUsuarioOutputPort {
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

    @Override
    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return repository.findAllByOrderByNomeAsc().stream()
                .map(UsuarioPersistenceAdapter::resumoToDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Usuario> buscarPorCodigo(Long codigo) {
        return repository.findByCodigo(codigo).map(UsuarioPersistenceAdapter::resumoToDomain);
    }

    @Override
    @Transactional
    public boolean atualizar(Long codigo, String novaSenha, int perfil) {
        log.info("Tentativa de edição do usuário codigo={}", codigo);
        int linhasAtualizadas = novaSenha == null
                ? repository.atualizarPerfilPorCodigo(codigo, perfil)
                : repository.atualizarSenhaEPerfilPorCodigo(codigo, novaSenha, perfil);
        if (linhasAtualizadas > 0) {
            log.info("Usuário editado codigo={} perfil={} senhaAlterada={}", codigo, perfil, novaSenha != null);
        }
        return linhasAtualizadas > 0;
    }

    private static Usuario toDomain(UsuarioJpaEntity entity) {
        return new Usuario(entity.getCodigo(), entity.getNome(), entity.getPerfil());
    }

    private static Usuario resumoToDomain(UsuarioResumo resumo) {
        return new Usuario(resumo.getCodigo(), resumo.getNome(), resumo.getPerfil());
    }
}
