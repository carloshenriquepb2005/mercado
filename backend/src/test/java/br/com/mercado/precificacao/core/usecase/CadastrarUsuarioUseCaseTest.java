package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.exception.UsuarioJaExisteException;
import br.com.mercado.precificacao.core.model.NovoUsuario;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.CadastrarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.mockito.InOrder;

class CadastrarUsuarioUseCaseTest {
    private AutenticarUsuarioInputPort autenticar;
    private ListarPerfisAcessoOutputPort perfis;
    private CadastrarUsuarioOutputPort cadastrar;
    private CadastrarUsuarioUseCase useCase;

    @BeforeEach
    void setUp() {
        autenticar = mock(AutenticarUsuarioInputPort.class);
        perfis = mock(ListarPerfisAcessoOutputPort.class);
        cadastrar = mock(CadastrarUsuarioOutputPort.class);
        useCase = new CadastrarUsuarioUseCase(autenticar, perfis, cadastrar, new UsuarioService());

        when(autenticar.executar("Admin", "segredo")).thenReturn(new Usuario(1L, "Admin", 3));
        when(perfis.listar()).thenReturn(List.of(
                new PerfilAcesso(1, "Usuário"), new PerfilAcesso(2, "Gerencial"), new PerfilAcesso(3, "Admin")));
        when(cadastrar.existePorNome("MARIA")).thenReturn(false);
    }

    @Test
    void deveCadastrarUsuarioAposValidarAdministradorEDados() {
        Usuario criado = new Usuario(60L, "MARIA", 2);
        when(cadastrar.cadastrar(new NovoUsuario("MARIA", "1234", 2))).thenReturn(criado);

        Usuario resultado = useCase.executar("Admin", "segredo", "  Maria ", "1234", 2);

        assertThat(resultado).isEqualTo(criado);
        InOrder ordem = inOrder(autenticar, perfis, cadastrar);
        ordem.verify(autenticar).executar("Admin", "segredo");
        ordem.verify(perfis).listar();
        ordem.verify(cadastrar).existePorNome("MARIA");
        ordem.verify(cadastrar).cadastrar(new NovoUsuario("MARIA", "1234", 2));
    }

    @Test
    void deveRecusarAdministradorComCredenciaisInvalidasSemValidarDadosNemGravar() {
        when(autenticar.executar("Admin", "errada")).thenThrow(new CredenciaisInvalidasException());

        assertThrows(CredenciaisInvalidasException.class,
                () -> useCase.executar("Admin", "errada", "", "", null));

        verifyNoInteractions(perfis, cadastrar);
    }

    @Test
    void deveNegarAcessoQuandoUsuarioNaoForPerfil3() {
        when(autenticar.executar("Gerente", "123")).thenReturn(new Usuario(2L, "Gerente", 2));
        when(autenticar.executar("Comum", "123")).thenReturn(new Usuario(3L, "Comum", 1));

        assertThrows(AcessoNegadoException.class,
                () -> useCase.executar("Gerente", "123", "Maria", "1234", 2));
        assertThrows(AcessoNegadoException.class,
                () -> useCase.executar("Comum", "123", "Maria", "1234", 2));

        verifyNoInteractions(perfis, cadastrar);
    }

    @Test
    void deveRecusarDadosInvalidosSemGravar() {
        assertThrows(UsuarioInvalidoException.class,
                () -> useCase.executar("Admin", "segredo", " ", "1234", 2));
        assertThrows(UsuarioInvalidoException.class,
                () -> useCase.executar("Admin", "segredo", "Maria", "", 2));
        assertThrows(UsuarioInvalidoException.class,
                () -> useCase.executar("Admin", "segredo", "Maria", "1234", null));

        verify(cadastrar, never()).cadastrar(any());
    }

    @Test
    void deveRecusarPerfilInexistenteEmPerfilAcesso() {
        assertThrows(UsuarioInvalidoException.class,
                () -> useCase.executar("Admin", "segredo", "Maria", "1234", 9));

        verify(cadastrar, never()).existePorNome(any());
        verify(cadastrar, never()).cadastrar(any());
    }

    @Test
    void deveBloquearNomeJaCadastrado() {
        when(cadastrar.existePorNome("MARIA")).thenReturn(true);

        assertThrows(UsuarioJaExisteException.class,
                () -> useCase.executar("Admin", "segredo", "Maria", "1234", 2));

        verify(cadastrar, never()).cadastrar(any());
    }
}
