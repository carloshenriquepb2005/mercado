package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.FiltroLogs;
import br.com.mercado.precificacao.core.model.PaginaLogs;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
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

class ConsultarHistoricoPessoalUseCaseTest {
    private AutenticarUsuarioInputPort autenticar;
    private ConsultarLogsAlteracaoOutputPort consultar;
    private ConsultarHistoricoPessoalUseCase useCase;

    @BeforeEach
    void setUp() {
        autenticar = mock(AutenticarUsuarioInputPort.class);
        consultar = mock(ConsultarLogsAlteracaoOutputPort.class);
        useCase = new ConsultarHistoricoPessoalUseCase(autenticar, consultar, new LogAlteracaoService());
    }

    @Test
    void deveConsultarSomenteOsLogsDoUsuarioAutenticadoComPaginacaoPadrao() {
        // Arrange
        PaginaLogs pagina = new PaginaLogs(List.of(), 0, 20, 0, 0);
        when(autenticar.executar("maria", "1234")).thenReturn(new Usuario(7L, "MARIA", 2));
        when(consultar.consultar(new FiltroLogs(null, null, "MARIA", null, null, 0, 20))).thenReturn(pagina);

        // Act
        PaginaLogs resultado = useCase.executar("maria", "1234", consultaVazia());

        // Assert
        assertThat(resultado).isSameAs(pagina);
    }

    @Test
    void deveAplicarBuscaAcaoPeriodoEPaginacaoSempreRestritosAoUsuarioAutenticado() {
        // Arrange
        PaginaLogs pagina = new PaginaLogs(List.of(), 2, 50, 0, 0);
        when(autenticar.executar("Maria", "1234")).thenReturn(new Usuario(7L, "MARIA", 2));
        when(consultar.consultar(new FiltroLogs(LocalDateTime.of(2026, 11, 1, 0, 0),
                LocalDateTime.of(2026, 12, 1, 0, 0), "MARIA", "refri", AcaoLog.ENTRADA_ESTOQUE_APP, 2, 50)))
                .thenReturn(pagina);

        // Act
        PaginaLogs resultado = useCase.executar("Maria", "1234", new ConsultaLogs(LocalDate.of(2026, 11, 1), null,
                LocalDate.of(2026, 11, 30), null, " refri ", AcaoLog.ENTRADA_ESTOQUE_APP, 2, 50));

        // Assert
        assertThat(resultado).isSameAs(pagina);
    }

    @Test
    void deveFiltrarPeloNomeDoAutenticadoMesmoParaAdministrador() {
        // Arrange: o histórico pessoal nunca mostra logs de outros usuários, nem para o perfil 3
        PaginaLogs pagina = new PaginaLogs(List.of(), 0, 20, 0, 0);
        when(autenticar.executar("Admin", "segredo")).thenReturn(new Usuario(1L, "ADMIN", 3));
        when(consultar.consultar(new FiltroLogs(null, null, "ADMIN", null, null, 0, 20))).thenReturn(pagina);

        // Act / Assert
        assertThat(useCase.executar("Admin", "segredo", consultaVazia())).isSameAs(pagina);
    }

    @Test
    void deveRecusarCredenciaisInvalidasSemConsultar() {
        // Arrange
        when(autenticar.executar("Maria", "errada")).thenThrow(new CredenciaisInvalidasException());

        // Act / Assert
        assertThrows(CredenciaisInvalidasException.class,
                () -> useCase.executar("Maria", "errada", consultaVazia()));
        verifyNoInteractions(consultar);
    }

    @Test
    void deveRejeitarFiltrosOuPaginacaoInvalidosSemConsultar() {
        // Arrange
        when(autenticar.executar("Maria", "1234")).thenReturn(new Usuario(7L, "MARIA", 2));

        // Act / Assert
        assertThrows(IllegalArgumentException.class, () -> useCase.executar("Maria", "1234",
                new ConsultaLogs(null, null, null, null, null, null, -1, 20)));
        assertThrows(IllegalArgumentException.class, () -> useCase.executar("Maria", "1234",
                new ConsultaLogs(null, null, null, null, null, null, 0, 500)));
        assertThrows(IllegalArgumentException.class, () -> useCase.executar("Maria", "1234",
                new ConsultaLogs(null, LocalTime.of(8, 0), null, null, null, null, 0, 20)));
        verifyNoInteractions(consultar);
    }

    private static ConsultaLogs consultaVazia() {
        return new ConsultaLogs(null, null, null, null, null, null, null, null);
    }
}
