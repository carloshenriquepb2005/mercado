package br.com.mercado.precificacao.core.model;

/** Ações auditadas em {@code logs_alteracoes}. O sufixo {@code _APP} identifica registros gerados pelo app. */
public enum AcaoLog {
    ALTERACAO_PRECO_APP,
    ENTRADA_ESTOQUE_APP
}
