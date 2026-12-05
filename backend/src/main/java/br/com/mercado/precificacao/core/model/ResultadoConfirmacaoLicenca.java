package br.com.mercado.precificacao.core.model;

/** Resultado da confirmação da licença feita no login. Em todos os casos o login segue para a avaliação local. */
public enum ResultadoConfirmacaoLicenca {
    /** O servidor de licenças respondeu e o token novo foi gravado. */
    CONFIRMADA,
    /** Não há licença ativada nesta máquina: não há o que confirmar. */
    SEM_LICENCA,
    /** O servidor não respondeu a tempo; a renovação continua em segundo plano. */
    SEM_RESPOSTA,
    /** O servidor recusou ou estava indisponível; vale o token atual. */
    FALHOU
}
