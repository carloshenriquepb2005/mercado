package br.com.mercado.precificacao.adapter.output.persistence;

import br.com.mercado.precificacao.adapter.output.persistence.entity.LogAlteracaoJpaEntity;
import br.com.mercado.precificacao.adapter.output.persistence.repository.LogAlteracaoJpaRepository;
import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.FiltroLogs;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.PaginaLogs;
import br.com.mercado.precificacao.util.CapturaLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LogAlteracaoPersistenceAdapterTest {
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 30, 10, 15, 30);

    private LogAlteracaoJpaRepository repository;
    private LogAlteracaoPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(LogAlteracaoJpaRepository.class);
        adapter = new LogAlteracaoPersistenceAdapter(repository);
    }

    @Test
    void deveRegistrarNoLogAAcaoEOProdutoSemUsuarioNemValores() {
        // Arrange
        List<LogAlteracao> logs = List.of(
                new LogAlteracao(null, AGORA, "MARIA", "produtos", "7891234567895", "Produto Secreto",
                        AcaoLog.ENTRADA_ESTOQUE_APP, "ESTOQUE_ATUAL", "1.000", "2.000"),
                new LogAlteracao(null, AGORA, "MARIA", "produtos", "7891234567895", "Produto Secreto",
                        AcaoLog.ENTRADA_ESTOQUE_APP, "PRECO_CUSTO", "3.10", "3.55"));

        try (CapturaLog captura = CapturaLog.de(LogAlteracaoPersistenceAdapter.class)) {
            // Act
            adapter.registrar(logs);

            // Assert
            assertThat(captura.texto()).contains(
                    "Registradas 2 linhas de auditoria acao=ENTRADA_ESTOQUE_APP produto=7891234567895");
            assertThat(captura.texto()).doesNotContain("MARIA", "Secreto", "3.55", "2.000");
        }
    }

    @Test
    void naoDeveRegistrarNoLogQuandoNaoHaLinhas() {
        try (CapturaLog captura = CapturaLog.de(LogAlteracaoPersistenceAdapter.class)) {
            adapter.registrar(List.of());

            assertThat(captura.eventos()).isEmpty();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void deveGravarTodasAsLinhasDeUmaVez() {
        // Arrange
        List<LogAlteracao> logs = List.of(
                new LogAlteracao(null, AGORA, "MARIA", "produtos", "123", "Produto",
                        AcaoLog.ENTRADA_ESTOQUE_APP, "ESTOQUE_ATUAL", "1.000", "2.000"),
                new LogAlteracao(null, AGORA, "MARIA", "produtos", "123", "Produto",
                        AcaoLog.ENTRADA_ESTOQUE_APP, "DATA_VENCIMENTO", null, "2027-03-15"));

        // Act
        adapter.registrar(logs);

        // Assert
        ArgumentCaptor<List<LogAlteracaoJpaEntity>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        LogAlteracaoJpaEntity primeira = captor.getValue().get(0);
        assertThat(primeira.getId()).isNull();
        assertThat(primeira.getDataHora()).isEqualTo(AGORA);
        assertThat(primeira.getUsuario()).isEqualTo("MARIA");
        assertThat(primeira.getTabela()).isEqualTo("produtos");
        assertThat(primeira.getCodigoProduto()).isEqualTo("123");
        assertThat(primeira.getDescricaoProduto()).isEqualTo("Produto");
        assertThat(primeira.getAcao()).isEqualTo(AcaoLog.ENTRADA_ESTOQUE_APP);
        assertThat(primeira.getCampo()).isEqualTo("ESTOQUE_ATUAL");
        assertThat(primeira.getValorAntigo()).isEqualTo("1.000");
        assertThat(primeira.getValorNovo()).isEqualTo("2.000");
        assertThat(captor.getValue().get(1).getValorAntigo()).isNull();
    }

    @Test
    void deveConsultarPaginadoOrdenadoPorDataEIdDecrescentes() {
        // Arrange
        LogAlteracaoJpaEntity entity = new LogAlteracaoJpaEntity(AGORA, "MARIA", "produtos", "123", "Produto",
                AcaoLog.ALTERACAO_PRECO_APP, "PRECO_UNITARIO", "9.50", "10.50");
        Pageable pageable = PageRequest.of(1, 20);
        Page<LogAlteracaoJpaEntity> pagina = new PageImpl<>(List.of(entity), pageable, 21);
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pagina);

        // Act
        PaginaLogs resultado = adapter.consultar(
                new FiltroLogs(LocalDateTime.of(2026, 11, 1, 0, 0), null, null, "maria", null, 1, 20));

        // Assert
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getSort().toString()).isEqualTo("dataHora: DESC,id: DESC");
        assertThat(resultado.pagina()).isEqualTo(1);
        assertThat(resultado.tamanho()).isEqualTo(20);
        assertThat(resultado.totalElementos()).isEqualTo(21);
        assertThat(resultado.totalPaginas()).isEqualTo(2);
        assertThat(resultado.itens()).containsExactly(new LogAlteracao(null, AGORA, "MARIA", "produtos", "123",
                "Produto", AcaoLog.ALTERACAO_PRECO_APP, "PRECO_UNITARIO", "9.50", "10.50"));
    }
}
