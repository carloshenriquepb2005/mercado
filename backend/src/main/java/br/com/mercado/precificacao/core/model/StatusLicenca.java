package br.com.mercado.precificacao.core.model;

import java.time.Instant;

public record StatusLicenca(
        SituacaoLicenca situacao,
        TipoLicenca tipo,
        String cnpj,
        Instant expiraEm,
        Long diasRestantes,
        Instant validoAte,
        String mensagem
) {
    public boolean ativa() {
        return situacao == SituacaoLicenca.ATIVA;
    }
}
