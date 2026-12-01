package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.FiltroLogs;
import br.com.mercado.precificacao.core.model.PaginaLogs;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.ConsultarLogsAlteracaoOutputPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ConsultarLogsAlteracaoUseCaseTest {
    private AutenticarUsuarioInputPort autenticar;
    private ConsultarLogsAlteracaoOutputPort consultar;
    private ConsultarLogsAlteracaoUseCase useCase;

    @BeforeEach
    void setUp() {
        autenticar = mock(AutenticarUsuarioInputPort.class);
        consultar = mock(ConsultarLogsAlteracaoOutputPort.class);
        useCase = new ConsultarLogsAlteracaoUseCase(autenticar, consultar, new UsuarioService(),
                new LogAlteracaoService());
    }

    @Test
    void deveConsultarComFiltroNormalizadoParaAdministrador() {
        // Arrange
        PaginaLogs pagina = new PaginaLogs(List.of(), 0, 20, 0, 0);
        when(autenticar.executar("Admin", "segredo")).thenReturn(new Usuario(1L, "ADMIN", 3));
        when(consultar.consultar(new FiltroLogs(LocalDateTime.of(2026, 11, 30, 8, 0),
                LocalDateTime.of(2026, 11, 30, 18, 31), null, "maria", AcaoLog.ALTERACAO_PRECO_APP, 0, 20)))
                .thenReturn(pagina);

        // Act
        PaginaLogs resultado = useCase.executar("Admin", "segredo", new ConsultaLogs(
                LocalDate.of(2026, 11, 30), LocalTime.of(8, 0), LocalDate.of(2026, 11, 30), LocalTime.of(18, 30),
                " maria ", AcaoLog.ALTERACAO_PRECO_APP, null, null));

        // Assert
        assertThat(resultado).isSameAs(pagina);
    }

    @Test
    void deveRecusarCredenciaisInvalidasSemConsultar() {
        // Arrange
        when(autenticar.executar("Admin", "errada")).thenThrow(new CredenciaisInvalidasException());

        // Act / Assert
        assertThrows(CredenciaisInvalidasException.class,
                () -> useCase.executar("Admin", "errada", consultaVazia()));
        verifyNoInteractions(consultar);
    }

    @Test
    void deveNegarAcessoQuandoNaoForAdministradorSemConsultar() {
        // Arrange
        when(autenticar.executar("Ana", "123")).thenReturn(new Usuario(7L, "ANA", 2));

        // Act / Assert
        assertThrows(AcessoNegadoException.class, () -> useCase.executar("Ana", "123", consultaVazia()));
        verifyNoInteractions(consultar);
    }

    @Test
    void deveRejeitarConsultaInvalidaSemConsultar() {
        // Arrange
        when(autenticar.executar("Admin", "segredo")).thenReturn(new Usuario(1L, "ADMIN", 3));

        // Act / Assert
        assertThrows(IllegalArgumentException.class, () -> useCase.executar("Admin", "segredo",
                new ConsultaLogs(null, null, null, null, null, null, 0, 500)));
        assertThrows(IllegalArgumentException.class, () -> useCase.executar("Admin", "segredo",
                new ConsultaLogs(null, LocalTime.of(8, 0), null, null, null, null, 0, 20)));
        verifyNoInteractions(consultar);
    }

    private static ConsultaLogs consultaVazia() {
        return new ConsultaLogs(null, null, null, null, null, null, null, null);
    }
}
