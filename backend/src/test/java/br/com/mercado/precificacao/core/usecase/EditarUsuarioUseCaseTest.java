package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.exception.UsuarioNaoEncontradoException;
import br.com.mercado.precificacao.core.model.PerfilAcesso;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.EditarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EditarUsuarioUseCaseTest {
    private static final Usuario ADMIN = new Usuario(1L, "ADMIN", 3);
    private static final Usuario ANA = new Usuario(7L, "ANA", 1);

    private AutenticarUsuarioInputPort autenticar;
    private ListarPerfisAcessoOutputPort perfis;
    private EditarUsuarioOutputPort editar;
    private EditarUsuarioUseCase useCase;

    @BeforeEach
    void setUp() {
        autenticar = mock(AutenticarUsuarioInputPort.class);
        perfis = mock(ListarPerfisAcessoOutputPort.class);
        editar = mock(EditarUsuarioOutputPort.class);
        useCase = new EditarUsuarioUseCase(autenticar, perfis, editar, new UsuarioService());

        when(autenticar.executar("Admin", "segredo")).thenReturn(ADMIN);
        when(perfis.listar()).thenReturn(List.of(
                new PerfilAcesso(1, "Usuário"), new PerfilAcesso(2, "Gerencial"), new PerfilAcesso(3, "Admin")));
        when(editar.buscarPorCodigo(7L)).thenReturn(Optional.of(ANA));
        when(editar.buscarPorCodigo(1L)).thenReturn(Optional.of(ADMIN));
        when(editar.atualizar(anyLong(), any(), anyInt())).thenReturn(true);
    }

    @Test
    void deveAtualizarSenhaEPerfilQuandoASenhaForInformada() {
        Usuario resultado = useCase.executar("Admin", "segredo", 7L, "nova", 2);

        assertThat(resultado).isEqualTo(new Usuario(7L, "ANA", 2));
        verify(editar).atualizar(7L, "nova", 2);
    }

    @Test
    void deveManterASenhaQuandoVaziaOuNula() {
        useCase.executar("Admin", "segredo", 7L, "", 2);
        useCase.executar("Admin", "segredo", 7L, null, 3);

        verify(editar).atualizar(7L, null, 2);
        verify(editar).atualizar(7L, null, 3);
    }

    @Test
    void deveRecusarAdministradorComCredenciaisInvalidasSemTocarNoBanco() {
        when(autenticar.executar("Admin", "errada")).thenThrow(new CredenciaisInvalidasException());

        assertThrows(CredenciaisInvalidasException.class,
                () -> useCase.executar("Admin", "errada", 7L, "nova", 2));

        verifyNoInteractions(editar, perfis);
    }

    @Test
    void deveNegarAcessoQuandoNaoForAdministrador() {
        when(autenticar.executar("Ana", "123")).thenReturn(ANA);

        assertThrows(AcessoNegadoException.class, () -> useCase.executar("Ana", "123", 7L, "nova", 2));

        verifyNoInteractions(editar, perfis);
    }

    @Test
    void deveRecusarCodigoInvalido() {
        assertThrows(UsuarioInvalidoException.class, () -> useCase.executar("Admin", "segredo", null, "x", 2));
        assertThrows(UsuarioInvalidoException.class, () -> useCase.executar("Admin", "segredo", 0L, "x", 2));

        verify(editar, never()).atualizar(anyLong(), any(), anyInt());
    }

    @Test
    void deveRetornarNaoEncontradoQuandoOUsuarioNaoExiste() {
        when(editar.buscarPorCodigo(99L)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> useCase.executar("Admin", "segredo", 99L, "nova", 2));

        verify(editar, never()).atualizar(anyLong(), any(), anyInt());
    }

    @Test
    void deveRetornarNaoEncontradoQuandoOUsuarioSomeAntesDaGravacao() {
        when(editar.atualizar(7L, "nova", 2)).thenReturn(false);

        assertThrows(UsuarioNaoEncontradoException.class,
                () -> useCase.executar("Admin", "segredo", 7L, "nova", 2));
    }

    @Test
    void deveRecusarPerfilAusenteOuInexistente() {
        assertThrows(UsuarioInvalidoException.class, () -> useCase.executar("Admin", "segredo", 7L, "nova", null));
        assertThrows(UsuarioInvalidoException.class, () -> useCase.executar("Admin", "segredo", 7L, "nova", 9));

        verify(editar, never()).atualizar(anyLong(), any(), anyInt());
    }

    @Test
    void deveRecusarSenhaInvalidaSemGravar() {
        assertThrows(UsuarioInvalidoException.class,
                () -> useCase.executar("Admin", "segredo", 7L, "   ", 2));
        assertThrows(UsuarioInvalidoException.class,
                () -> useCase.executar("Admin", "segredo", 7L, "12345678901", 2));

        verify(editar, never()).atualizar(anyLong(), any(), anyInt());
    }

    @Test
    void deveBloquearQueOAdministradorAltereOProprioPerfil() {
        assertThrows(AcessoNegadoException.class, () -> useCase.executar("Admin", "segredo", 1L, "nova", 2));

        verify(editar, never()).atualizar(anyLong(), any(), anyInt());
    }

    @Test
    void devePermitirQueOAdministradorTroqueAPropriaSenhaMantendoOPerfil() {
        Usuario resultado = useCase.executar("Admin", "segredo", 1L, "nova", 3);

        assertThat(resultado).isEqualTo(new Usuario(1L, "ADMIN", 3));
        verify(editar).atualizar(1L, "nova", 3);
    }

    @Test
    void devePermitirReenviarOProprioPerfilSemSenha() {
        useCase.executar("Admin", "segredo", 1L, null, 3);

        verify(editar).atualizar(eqLong(1L), isNull(), anyInt());
    }

    private static Long eqLong(long valor) {
        return org.mockito.ArgumentMatchers.eq(valor);
    }
}
