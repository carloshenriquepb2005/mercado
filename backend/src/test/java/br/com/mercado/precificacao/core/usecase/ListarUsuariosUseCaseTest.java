package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.ListarUsuariosOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ListarUsuariosUseCaseTest {
    private AutenticarUsuarioInputPort autenticar;
    private ListarUsuariosOutputPort listar;
    private ListarUsuariosUseCase useCase;

    @BeforeEach
    void setUp() {
        autenticar = mock(AutenticarUsuarioInputPort.class);
        listar = mock(ListarUsuariosOutputPort.class);
        useCase = new ListarUsuariosUseCase(autenticar, listar, new UsuarioService());
    }

    @Test
    void deveListarUsuariosParaAdministrador() {
        List<Usuario> usuarios = List.of(new Usuario(1L, "ADMIN", 3), new Usuario(7L, "ANA", 2));
        when(autenticar.executar("Admin", "segredo")).thenReturn(new Usuario(1L, "ADMIN", 3));
        when(listar.listar()).thenReturn(usuarios);

        assertThat(useCase.executar("Admin", "segredo")).isEqualTo(usuarios);
    }

    @Test
    void deveRecusarCredenciaisInvalidasSemListar() {
        when(autenticar.executar("Admin", "errada")).thenThrow(new CredenciaisInvalidasException());

        assertThrows(CredenciaisInvalidasException.class, () -> useCase.executar("Admin", "errada"));

        verifyNoInteractions(listar);
    }

    @Test
    void deveNegarAcessoQuandoNaoForAdministradorSemListar() {
        when(autenticar.executar("Ana", "123")).thenReturn(new Usuario(7L, "ANA", 2));

        assertThrows(AcessoNegadoException.class, () -> useCase.executar("Ana", "123"));

        verifyNoInteractions(listar);
    }
}
