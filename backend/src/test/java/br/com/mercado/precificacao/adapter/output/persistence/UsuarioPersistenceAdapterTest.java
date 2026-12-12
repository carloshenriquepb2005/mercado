package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.entity.UsuarioJpaEntity;
import br.com.mercado.precificacao.adapter.output.persistence.repository.UsuarioJpaRepository;
import br.com.mercado.precificacao.adapter.output.persistence.repository.UsuarioResumo;
import br.com.mercado.precificacao.core.model.NovoUsuario;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.util.ContextoLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UsuarioPersistenceAdapterTest {
    private UsuarioJpaRepository repository;
    private UsuarioPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(UsuarioJpaRepository.class);
        adapter = new UsuarioPersistenceAdapter(repository);
    }

    @Test
    void deveBuscarPorNomeESenhaSemExporSenha() {
        when(repository.buscarPorNomeESenhaExata("Carlos", "123"))
                .thenReturn(Optional.of(resumo(7L, "Carlos", 3)));
        Usuario usuario = adapter.buscarPorNomeESenha("Carlos", "123").orElseThrow();
        assertEquals(7L, usuario.codigo());
        assertEquals("Carlos", usuario.nome());
        assertEquals(3, usuario.perfil());
        verify(repository).buscarPorNomeESenhaExata("Carlos", "123");
    }

    @Test
    void deveDeixarSoOCodigoDoUsuarioAutenticadoNoContextoDoLog() {
        when(repository.buscarPorNomeESenhaExata("Carlos", "123"))
                .thenReturn(Optional.of(resumo(7L, "Carlos", 3)));
        MDC.clear();

        adapter.buscarPorNomeESenha("Carlos", "123");

        assertEquals("7", MDC.get(ContextoLog.USUARIO_CODIGO));
        assertFalse(MDC.getCopyOfContextMap().containsValue("Carlos"));
        MDC.clear();
    }

    @Test
    void naoDeveMarcarOContextoQuandoAsCredenciaisNaoConferem() {
        when(repository.buscarPorNomeESenhaExata("Carlos", "errada")).thenReturn(Optional.empty());
        MDC.clear();

        assertTrue(adapter.buscarPorNomeESenha("Carlos", "errada").isEmpty());
        assertTrue(adapter.buscarPorNomeESenha("Carlos", "senha 漢字 fora do latin1").isEmpty());

        assertNull(MDC.get(ContextoLog.USUARIO_CODIGO));
    }

    @Test
    void deveVerificarExistenciaPorNomeSemDiferenciarMaiusculas() {
        when(repository.existsByNomeIgnoreCase("maria")).thenReturn(true);
        assertTrue(adapter.existePorNome("maria"));
        verify(repository).existsByNomeIgnoreCase("maria");
    }

    @Test
    void deveCadastrarUsuarioSemCodigoEDevolverOCodigoGerado() {
        when(repository.save(any(UsuarioJpaEntity.class)))
                .thenReturn(new UsuarioJpaEntity(60L, "Maria", "1234", 2));

        Usuario criado = adapter.cadastrar(new NovoUsuario("Maria", "1234", 2));

        assertEquals(new Usuario(60L, "Maria", 2), criado);
        ArgumentCaptor<UsuarioJpaEntity> captor = ArgumentCaptor.forClass(UsuarioJpaEntity.class);
        verify(repository).save(captor.capture());
        assertNull(captor.getValue().getCodigo());
        assertEquals("Maria", captor.getValue().getNome());
        assertEquals(2, captor.getValue().getPerfil());
    }

    @Test
    void deveListarUsuariosPelaProjecaoSemSenha() {
        when(repository.findAllByOrderByNomeAsc()).thenReturn(List.of(resumo(7L, "ANA", 2), resumo(1L, "ADMIN", 3)));

        assertEquals(List.of(new Usuario(7L, "ANA", 2), new Usuario(1L, "ADMIN", 3)), adapter.listar());
    }

    @Test
    void deveBuscarUsuarioPorCodigoPelaProjecao() {
        when(repository.findByCodigo(7L)).thenReturn(Optional.of(resumo(7L, "ANA", 2)));
        when(repository.findByCodigo(99L)).thenReturn(Optional.empty());

        assertEquals(new Usuario(7L, "ANA", 2), adapter.buscarPorCodigo(7L).orElseThrow());
        assertTrue(adapter.buscarPorCodigo(99L).isEmpty());
    }

    @Test
    void deveAtualizarSomentePerfilQuandoNaoHouverNovaSenha() {
        when(repository.atualizarPerfilPorCodigo(7L, 2)).thenReturn(1);

        assertTrue(adapter.atualizar(7L, null, 2));

        verify(repository).atualizarPerfilPorCodigo(7L, 2);
        verify(repository, never()).atualizarSenhaEPerfilPorCodigo(anyLong(), anyString(), anyInt());
    }

    @Test
    void deveAtualizarSenhaEPerfilQuandoHouverNovaSenha() {
        when(repository.atualizarSenhaEPerfilPorCodigo(7L, "nova", 2)).thenReturn(1);

        assertTrue(adapter.atualizar(7L, "nova", 2));

        verify(repository).atualizarSenhaEPerfilPorCodigo(7L, "nova", 2);
        verify(repository, never()).atualizarPerfilPorCodigo(anyLong(), anyInt());
    }

    @Test
    void deveInformarQuandoNenhumaLinhaForAtualizada() {
        when(repository.atualizarPerfilPorCodigo(99L, 2)).thenReturn(0);

        assertFalse(adapter.atualizar(99L, null, 2));
    }

    /** Implementação simples da projeção (os componentes do record são os getters da interface). */
    private record ResumoFake(Long getCodigo, String getNome, Integer getPerfil) implements UsuarioResumo {
    }

    private static UsuarioResumo resumo(Long codigo, String nome, Integer perfil) {
        return new ResumoFake(codigo, nome, perfil);
    }

    @Test
    void deveRetornarVazioParaCredenciaisInexistentes() {
        when(repository.buscarPorNomeESenhaExata("Carlos", "x")).thenReturn(Optional.empty());
        assertTrue(adapter.buscarPorNomeESenha("Carlos", "x").isEmpty());
    }

    @Test
    void naoDeveConsultarSenhaComCaractereForaDoLatin1() {
        // Na conversão para latin1 o emoji viraria "?" e poderia coincidir com uma senha gravada com "?".
        assertTrue(adapter.buscarPorNomeESenha("Carlos", "a\uD83D\uDE00").isEmpty());
        verify(repository, never()).buscarPorNomeESenhaExata(anyString(), anyString());
    }

    @Test
    void oLoginDeveCompararASenhaDeFormaExataSemSelecionarASenha() throws NoSuchMethodException {
        // A collation latin1_swedish_ci ignoraria maiúsculas/minúsculas e espaços no fim da senha.
        String sql = UsuarioJpaRepository.class.getMethod("buscarPorNomeESenhaExata", String.class, String.class)
                .getAnnotation(org.springframework.data.jpa.repository.Query.class).value();
        assertTrue(sql.contains("BINARY u.SENHA = BINARY CONVERT(:senha USING latin1)"));
        assertFalse(sql.substring(0, sql.indexOf("FROM")).contains("SENHA"));
    }
}
