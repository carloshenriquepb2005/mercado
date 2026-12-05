package br.com.mercado.precificacao.port.input;

import br.com.mercado.precificacao.core.model.ResultadoConfirmacaoLicenca;

public interface ConfirmarLicencaNoLoginInputPort {
    /**
     * Confirma a licença no servidor de licenças antes do login, para que um bloqueio feito no painel
     * valha já neste login. Nunca lança: sem resposta a tempo ou com falha, vale o token atual.
     */
    ResultadoConfirmacaoLicenca executar();
}
