package br.com.mercado.precificacao.core.model;

/** Situação da licença deste servidor, avaliada a cada requisição. Só ATIVA libera a API. */
public enum SituacaoLicenca {
    ATIVA,
    NAO_ATIVADA,
    EXPIRADA,
    REVOGADA,
    RENOVACAO_PENDENTE,
    RELOGIO_INCONSISTENTE,
    INVALIDA
}
