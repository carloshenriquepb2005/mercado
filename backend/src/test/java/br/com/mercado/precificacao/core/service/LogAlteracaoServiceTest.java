package br.com.mercado.precificacao.core.service;

import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.EntradaEstoque;
import br.com.mercado.precificacao.core.model.FiltroLogs;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.NovaEntradaEstoque;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.core.model.Usuario;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LogAlteracaoServiceTest {
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 30, 10, 15, 30);
    private static final Usuario USUARIO = new Usuario(7L, "MARIA", 2);

    private final LogAlteracaoService service = new LogAlteracaoService();

    @Test
    void devePreencherSnapshotsDePrecoComEscalaDoBanco() {
        // Act
        List<LogAlteracao> logs = service.montarLogsPreco(USUARIO, produto("9.5"), new BigDecimal("10.5"), AGORA);

        // Assert
        assertThat(logs).containsExactly(new LogAlteracao(null, AGORA, "MARIA", "produtos", "7891234567890",
                "Refrigerante 2L", AcaoLog.ALTERACAO_PRECO_APP, "PRECO_UNITARIO", "9.50", "10.50"));
    }

    @Test
    void deveGravarPrecoAntigoNuloQuandoProdutoNaoTinhaPreco() {
        // Act
        List<LogAlteracao> logs = service.montarLogsPreco(USUARIO, produto(null), new BigDecimal("10.00"), AGORA);

        // Assert
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).valorAntigo()).isNull();
        assertThat(logs.get(0).valorNovo()).isEqualTo("10.00");
    }

    @Test
    void naoDeveGerarLogQuandoPrecoNaoMudou() {
        // Act / Assert
        assertThat(service.montarLogsPreco(USUARIO, produto("9.50"), new BigDecimal("9.5"), AGORA)).isEmpty();
    }

    @Test
    void deveGerarEstoqueCustoEVencimentoNaEntrada() {
        // Arrange
        EntradaEstoque resultado = new EntradaEstoque(15L, new BigDecimal("18.5"), new BigDecimal("31"),
                new BigDecimal("6.9"), new BigDecimal("7.35"));

        // Act
        List<LogAlteracao> logs = service.montarLogsEntrada(
                USUARIO, produto("9.50"), resultado, entrada(LocalDate.of(2027, 3, 15)), AGORA);

        // Assert
        assertThat(logs).extracting(LogAlteracao::campo)
                .containsExactly("ESTOQUE_ATUAL", "PRECO_CUSTO", "DATA_VENCIMENTO");
        assertThat(logs).extracting(LogAlteracao::valorAntigo).containsExactly("18.500", "6.90", null);
        assertThat(logs).extracting(LogAlteracao::valorNovo).containsExactly("31.000", "7.35", "2027-03-15");
        assertThat(logs).extracting(LogAlteracao::acao).containsOnly(AcaoLog.ENTRADA_ESTOQUE_APP);
        assertThat(logs).extracting(LogAlteracao::dataHora).containsOnly(AGORA);
    }

    @Test
    void deveOmitirCustoQuandoNaoMudouEVencimentoQuandoNaoInformado() {
        // Arrange
        EntradaEstoque resultado = new EntradaEstoque(15L, BigDecimal.ZERO, new BigDecimal("2.000"),
                new BigDecimal("7.35"), new BigDecimal("7.350"));

        // Act
        List<LogAlteracao> logs = service.montarLogsEntrada(USUARIO, produto("9.50"), resultado, entrada(null), AGORA);

        // Assert
        assertThat(logs).extracting(LogAlteracao::campo).containsExactly("ESTOQUE_ATUAL");
        assertThat(logs.get(0).valorAntigo()).isEqualTo("0.000");
    }

    @Test
    void deveGerarCustoQuandoAnteriorForNuloEAtualPreenchido() {
        // Arrange
        EntradaEstoque resultado = new EntradaEstoque(15L, BigDecimal.ONE, new BigDecimal("2"), null,
                new BigDecimal("7.35"));

        // Act
        List<LogAlteracao> logs = service.montarLogsEntrada(USUARIO, produto("9.50"), resultado, entrada(null), AGORA);

        // Assert
        assertThat(logs).extracting(LogAlteracao::campo).containsExactly("ESTOQUE_ATUAL", "PRECO_CUSTO");
        assertThat(logs.get(1).valorAntigo()).isNull();
        assertThat(logs.get(1).valorNovo()).isEqualTo("7.35");
    }

    @Test
    void deveGerarCustoQuandoAnteriorPreenchidoEAtualNulo() {
        // Arrange
        EntradaEstoque resultado = new EntradaEstoque(15L, BigDecimal.ONE, new BigDecimal("2"),
                new BigDecimal("7.35"), null);

        // Act
        List<LogAlteracao> logs = service.montarLogsEntrada(USUARIO, produto("9.50"), resultado, entrada(null), AGORA);

        // Assert
        assertThat(logs).extracting(LogAlteracao::campo).containsExactly("ESTOQUE_ATUAL", "PRECO_CUSTO");
        assertThat(logs.get(1).valorNovo()).isNull();
    }

    @Test
    void devePadronizarConsultaSemValores() {
        // Act
        FiltroLogs filtro = service.montarFiltro(consulta(null, null, null, null, null, null, null, null));

        // Assert
        assertThat(filtro).isEqualTo(new FiltroLogs(null, null, null, null, null, 0, 20));
    }

    @Test
    void deveAparaBuscaEIgnorarEspacosEmBranco() {
        // Act
        FiltroLogs comEspacos = service.montarFiltro(consulta(null, null, null, null, "  maria 789 ",
                AcaoLog.ENTRADA_ESTOQUE_APP, 2, 50));
        FiltroLogs vazia = service.montarFiltro(consulta(null, null, null, null, "   ", null, null, null));

        // Assert
        assertThat(comEspacos).isEqualTo(new FiltroLogs(null, null, null, "maria 789",
                AcaoLog.ENTRADA_ESTOQUE_APP, 2, 50));
        assertThat(vazia.busca()).isNull();
    }

    @Test
    void deveRejeitarBuscaMaiorQueSessentaCaracteres() {
        // Act / Assert
        assertThat(service.montarFiltro(consulta(null, null, null, null, "a".repeat(60), null, null, null)).busca())
                .hasSize(60);
        assertThatThrownBy(() -> service.montarFiltro(
                consulta(null, null, null, null, "a".repeat(61), null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60");
    }

    @Test
    void deveUsarODiaInteiroQuandoNaoHouverHora() {
        // Act
        FiltroLogs filtro = service.montarFiltro(consulta(LocalDate.of(2026, 11, 1), null,
                LocalDate.of(2026, 11, 30), null, null, null, null, null));

        // Assert
        assertThat(filtro.inicio()).isEqualTo(LocalDateTime.of(2026, 11, 1, 0, 0));
        assertThat(filtro.fimExclusivo()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
    }

    @Test
    void deveAplicarHorasInformadasIncluindoOMinutoFinal() {
        // Act
        FiltroLogs filtro = service.montarFiltro(consulta(LocalDate.of(2026, 11, 30), LocalTime.of(8, 30, 45),
                LocalDate.of(2026, 11, 30), LocalTime.of(18, 59, 10), null, null, null, null));

        // Assert: segundos são descartados; o minuto final entra (limite exclusivo no minuto seguinte)
        assertThat(filtro.inicio()).isEqualTo(LocalDateTime.of(2026, 11, 30, 8, 30));
        assertThat(filtro.fimExclusivo()).isEqualTo(LocalDateTime.of(2026, 11, 30, 19, 0));
    }

    @Test
    void deveAceitarHoraSomenteEmUmDosLados() {
        // Act
        FiltroLogs soInicial = service.montarFiltro(consulta(LocalDate.of(2026, 11, 30), LocalTime.of(14, 0),
                LocalDate.of(2026, 11, 30), null, null, null, null, null));
        FiltroLogs soFinal = service.montarFiltro(consulta(LocalDate.of(2026, 11, 29), null,
                LocalDate.of(2026, 11, 30), LocalTime.of(10, 0), null, null, null, null));

        // Assert
        assertThat(soInicial.inicio()).isEqualTo(LocalDateTime.of(2026, 11, 30, 14, 0));
        assertThat(soInicial.fimExclusivo()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
        assertThat(soFinal.inicio()).isEqualTo(LocalDateTime.of(2026, 11, 29, 0, 0));
        assertThat(soFinal.fimExclusivo()).isEqualTo(LocalDateTime.of(2026, 11, 30, 10, 1));
    }

    @Test
    void deveAceitarSomenteUmDosLimitesDoPeriodo() {
        // Act
        FiltroLogs soInicio = service.montarFiltro(consulta(LocalDate.of(2026, 11, 1), null, null, null,
                null, null, null, null));
        FiltroLogs soFim = service.montarFiltro(consulta(null, null, LocalDate.of(2026, 11, 1), null,
                null, null, null, null));

        // Assert
        assertThat(soInicio.inicio()).isNotNull();
        assertThat(soInicio.fimExclusivo()).isNull();
        assertThat(soFim.inicio()).isNull();
        assertThat(soFim.fimExclusivo()).isEqualTo(LocalDateTime.of(2026, 11, 2, 0, 0));
    }

    @Test
    void deveExigirADataJuntoComAHora() {
        // Act / Assert
        assertThatThrownBy(() -> service.montarFiltro(consulta(null, LocalTime.of(8, 0), null, null,
                null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("data inicial");
        assertThatThrownBy(() -> service.montarFiltro(consulta(null, null, null, LocalTime.of(8, 0),
                null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("data final");
    }

    @Test
    void deveRejeitarPeriodoInvertidoMesmoNoMesmoDiaComHorasInvertidas() {
        // Act / Assert
        assertThatThrownBy(() -> service.montarFiltro(consulta(LocalDate.of(2026, 11, 30), null,
                LocalDate.of(2026, 11, 1), null, null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("período");
        assertThatThrownBy(() -> service.montarFiltro(consulta(LocalDate.of(2026, 11, 30), LocalTime.of(18, 0),
                LocalDate.of(2026, 11, 30), LocalTime.of(8, 0), null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deveAceitarPeriodoDeUmMinutoEDeUmDiaInteiro() {
        // Act / Assert
        assertThat(service.montarFiltro(consulta(LocalDate.of(2026, 11, 30), LocalTime.of(10, 5),
                LocalDate.of(2026, 11, 30), LocalTime.of(10, 5), null, null, null, null)).fimExclusivo())
                .isEqualTo(LocalDateTime.of(2026, 11, 30, 10, 6));
        assertThat(service.montarFiltro(consulta(LocalDate.of(2026, 11, 30), null,
                LocalDate.of(2026, 11, 30), null, null, null, null, null)).inicio())
                .isEqualTo(LocalDateTime.of(2026, 11, 30, 0, 0));
    }

    @Test
    void deveRejeitarPaginacaoInvalida() {
        // Act / Assert
        assertThatThrownBy(() -> service.montarFiltro(consulta(null, null, null, null, null, null, -1, 20)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.montarFiltro(consulta(null, null, null, null, null, null, 0, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.montarFiltro(consulta(null, null, null, null, null, null, 0, 51)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deveMontarFiltroPessoalComONomeDoUsuarioEPaginacaoPadrao() {
        // Act
        FiltroLogs padrao = service.montarFiltroPessoal("MARIA",
                consulta(null, null, null, null, null, null, null, null));
        FiltroLogs paginado = service.montarFiltroPessoal("MARIA",
                consulta(null, null, null, null, null, null, 3, 50));

        // Assert
        assertThat(padrao).isEqualTo(new FiltroLogs(null, null, "MARIA", null, null, 0, 20));
        assertThat(paginado).isEqualTo(new FiltroLogs(null, null, "MARIA", null, null, 3, 50));
    }

    @Test
    void deveAplicarNoFiltroPessoalAsMesmasRegrasDeBuscaAcaoEPeriodo() {
        // Act
        FiltroLogs filtro = service.montarFiltroPessoal("MARIA", consulta(LocalDate.of(2026, 11, 30),
                LocalTime.of(8, 0), LocalDate.of(2026, 11, 30), LocalTime.of(18, 30), "  refri ",
                AcaoLog.ENTRADA_ESTOQUE_APP, 1, 20));

        // Assert: o nome do usuário vem do parâmetro (autenticação), e os filtros seguem as regras do administrador
        assertThat(filtro).isEqualTo(new FiltroLogs(LocalDateTime.of(2026, 11, 30, 8, 0),
                LocalDateTime.of(2026, 11, 30, 18, 31), "MARIA", "refri", AcaoLog.ENTRADA_ESTOQUE_APP, 1, 20));
    }

    @Test
    void deveRejeitarNoFiltroPessoalAsMesmasConsultasInvalidas() {
        // Act / Assert
        assertThatThrownBy(() -> service.montarFiltroPessoal("MARIA",
                consulta(null, null, null, null, null, null, -1, 20)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.montarFiltroPessoal("MARIA",
                consulta(null, null, null, null, null, null, 0, 51)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.montarFiltroPessoal("MARIA",
                consulta(null, LocalTime.of(8, 0), null, null, null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.montarFiltroPessoal("MARIA",
                consulta(LocalDate.of(2026, 11, 30), null, LocalDate.of(2026, 11, 1), null, null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.montarFiltroPessoal("MARIA",
                consulta(null, null, null, null, "a".repeat(61), null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoDeveRestringirUsuarioNaConsultaDoAdministrador() {
        // Act / Assert
        assertThat(service.montarFiltro(consulta(null, null, null, null, null, null, null, null)).usuario()).isNull();
    }

    private static ConsultaLogs consulta(LocalDate dataInicial, LocalTime horaInicial, LocalDate dataFinal,
                                         LocalTime horaFinal, String busca, AcaoLog acao, Integer pagina,
                                         Integer tamanho) {
        return new ConsultaLogs(dataInicial, horaInicial, dataFinal, horaFinal, busca, acao, pagina, tamanho);
    }

    private static NovaEntradaEstoque entrada(LocalDate vencimento) {
        return new NovaEntradaEstoque(BigDecimal.ONE, BigDecimal.ONE, LocalDate.of(2026, 11, 30), vencimento,
                new BigDecimal("9999999.999"));
    }

    private static Produto produto(String precoVenda) {
        return new Produto(15L, "7891234567890", "Refrigerante 2L", "UN",
                precoVenda == null ? null : new BigDecimal(precoVenda), new BigDecimal("6.90"), "22021000",
                new BigDecimal("10.000"));
    }
}
