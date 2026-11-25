package br.com.mercado.precificacao.core.service;

import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.model.Usuario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsuarioServiceTest {
    private final UsuarioService service = new UsuarioService();

    @Test
    void deveIdentificarSomentePerfil3ComoAdministrador() {
        assertTrue(service.ehAdministrador(new Usuario(1L, "Admin", 3)));
        assertFalse(service.ehAdministrador(new Usuario(2L, "Gerente", 2)));
        assertFalse(service.ehAdministrador(new Usuario(3L, "Usuario", 1)));
    }

    @Test
    void deveAplicarTrimNoNomeEAceitarLimiteDeQuinzeCaracteres() {
        assertEquals("MARIA", service.validarNome("  Maria  "));
        assertEquals("123456789012345", service.validarNome("123456789012345"));
    }

    @Test
    void deveConverterONomeParaMaiusculasInclusiveComAcentos() {
        assertEquals("JOÃO CONCEIÇÃO", service.validarNome("João Conceição"));
        assertEquals("MARIA", service.validarNome("MARIA"));
    }

    @Test
    void deveValidarTamanhoECaracteresDepoisDeConverterParaMaiusculas() {
        // "ß" vira "SS": 8 letras viram 16 caracteres.
        assertThrows(UsuarioInvalidoException.class, () -> service.validarNome("ßßßßßßßß"));
        // "µ" (micro, latin1) vira "Μ" (mu grego), que o latin1 não representa.
        assertThrows(UsuarioInvalidoException.class, () -> service.validarNome("µ"));
    }

    @Test
    void deveRejeitarNomeVazioMuitoLongoOuComCaracteresForaDoLatin1() {
        assertThrows(UsuarioInvalidoException.class, () -> service.validarNome(null));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarNome("   "));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarNome("1234567890123456"));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarNome("Maria 😀"));
    }

    @Test
    void deveAceitarCaracteresDoLatin1ComAcento() {
        assertEquals("JOÃO CONCEIÇÃO", service.validarNome("João Conceição"));
        assertEquals("sénha€", service.validarSenha("sénha€"));
    }

    @Test
    void deveManterEspacosDaSenhaEAceitarLimiteDeDezCaracteres() {
        assertEquals(" ab ", service.validarSenha(" ab "));
        assertEquals("1234567890", service.validarSenha("1234567890"));
    }

    @Test
    void deveRejeitarSenhaVaziaMuitoLongaOuComCaracteresForaDoLatin1() {
        assertThrows(UsuarioInvalidoException.class, () -> service.validarSenha(null));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarSenha(""));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarSenha("   "));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarSenha("12345678901"));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarSenha("abc中"));
    }

    @Test
    void deveExigirPerfil() {
        assertEquals(2, service.validarPerfil(2));
        assertThrows(UsuarioInvalidoException.class, () -> service.validarPerfil(null));
    }
}
