package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.repository.SenhaCaixaJpaRepository;
import br.com.mercado.precificacao.adapter.output.persistence.repository.UsuarioJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfiguracaoPersistenceAdapterTest {
    private UsuarioJpaRepository usuarioRepository;
    private SenhaCaixaJpaRepository senhaCaixaRepository;
    private ConfiguracaoPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioJpaRepository.class);
        senhaCaixaRepository = mock(SenhaCaixaJpaRepository.class);
        adapter = new ConfiguracaoPersistenceAdapter(usuarioRepository, senhaCaixaRepository);
    }

    @Test
    void deveConsultarUsuarioDeReferenciaSemDiferenciarMaiusculas() {
        when(usuarioRepository.existsByNomeIgnoreCase("bruno")).thenReturn(true);
        assertTrue(adapter.existePorNome("bruno"));
        verify(usuarioRepository).existsByNomeIgnoreCase("bruno");
    }

    @Test
    void deveValidarSenhaSemAlterarTabelaLegada() {
        when(senhaCaixaRepository.contarPorSenhaExata("1234")).thenReturn(0L);
        assertFalse(adapter.existePorSenha("1234"));
        verify(senhaCaixaRepository).contarPorSenhaExata("1234");

        when(senhaCaixaRepository.contarPorSenhaExata("Ab1")).thenReturn(1L);
        assertTrue(adapter.existePorSenha("Ab1"));
    }

    @Test
    void naoDeveConsultarSenhaDoCaixaComCaractereForaDoLatin1() {
        assertFalse(adapter.existePorSenha("\uD83D\uDE00"));
        verify(senhaCaixaRepository, never()).contarPorSenhaExata(anyString());
    }

    @Test
    void aSenhaDoCaixaDeveSerComparadaDeFormaExata() throws NoSuchMethodException {
        String sql = SenhaCaixaJpaRepository.class.getMethod("contarPorSenhaExata", String.class)
                .getAnnotation(org.springframework.data.jpa.repository.Query.class).value();
        assertTrue(sql.contains("BINARY s.SENHA_CAIXA = BINARY CONVERT(:senha USING latin1)"));
    }
}
