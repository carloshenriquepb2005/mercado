package br.com.mercado.precificacao.adapter.output.persistence.entity;

import br.com.mercado.precificacao.core.model.AcaoLog;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Tabela de auditoria do app: somente INSERT e SELECT (nunca UPDATE ou DELETE). */
@Entity
@Table(name = "logs_alteracoes")
public class LogAlteracaoJpaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    private Long id;

    @Column(name = "DATA_HORA", nullable = false, updatable = false)
    private LocalDateTime dataHora;

    @Column(name = "USUARIO", length = 15, nullable = false, updatable = false)
    private String usuario;

    @Column(name = "TABELA", length = 50, nullable = false, updatable = false)
    private String tabela;

    @Column(name = "CODIGO_PRODUTO", length = 13, nullable = false, updatable = false)
    private String codigoProduto;

    @Column(name = "DESCRICAO_PRODUTO", length = 60, nullable = false, updatable = false)
    private String descricaoProduto;

    @Enumerated(EnumType.STRING)
    @Column(name = "ACAO", length = 30, nullable = false, updatable = false)
    private AcaoLog acao;

    @Column(name = "CAMPO", length = 30, nullable = false, updatable = false)
    private String campo;

    @Column(name = "VALOR_ANTIGO", length = 255, updatable = false)
    private String valorAntigo;

    @Column(name = "VALOR_NOVO", length = 255, updatable = false)
    private String valorNovo;

    protected LogAlteracaoJpaEntity() {
    }

    public LogAlteracaoJpaEntity(LocalDateTime dataHora, String usuario, String tabela, String codigoProduto,
                                 String descricaoProduto, AcaoLog acao, String campo, String valorAntigo,
                                 String valorNovo) {
        this.dataHora = dataHora;
        this.usuario = usuario;
        this.tabela = tabela;
        this.codigoProduto = codigoProduto;
        this.descricaoProduto = descricaoProduto;
        this.acao = acao;
        this.campo = campo;
        this.valorAntigo = valorAntigo;
        this.valorNovo = valorNovo;
    }

    public Long getId() { return id; }
    public LocalDateTime getDataHora() { return dataHora; }
    public String getUsuario() { return usuario; }
    public String getTabela() { return tabela; }
    public String getCodigoProduto() { return codigoProduto; }
    public String getDescricaoProduto() { return descricaoProduto; }
    public AcaoLog getAcao() { return acao; }
    public String getCampo() { return campo; }
    public String getValorAntigo() { return valorAntigo; }
    public String getValorNovo() { return valorNovo; }
}
