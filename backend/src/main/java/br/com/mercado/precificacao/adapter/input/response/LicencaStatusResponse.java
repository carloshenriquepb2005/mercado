package br.com.mercado.precificacao.adapter.input.response;

import java.time.OffsetDateTime;

public record LicencaStatusResponse(
        String situacao,
        boolean ativa,
        String tipo,
        String cnpj,
        OffsetDateTime expiraEm,
        Long diasRestantes,
        OffsetDateTime validoAte,
        String mensagem
) {
}
