package br.com.mercado.precificacao.adapter.input.mapper;

import br.com.mercado.precificacao.adapter.input.response.LicencaStatusResponse;
import br.com.mercado.precificacao.core.model.StatusLicenca;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public final class LicencaInputMapper {
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    public LicencaStatusResponse toResponse(StatusLicenca status) {
        return new LicencaStatusResponse(status.situacao().name(), status.ativa(),
                status.tipo() == null ? null : status.tipo().name(), status.cnpj(),
                dataHora(status.expiraEm()), status.diasRestantes(), dataHora(status.validoAte()),
                status.mensagem());
    }

    private static OffsetDateTime dataHora(Instant instante) {
        return instante == null ? null : instante.atZone(ZONE).toOffsetDateTime();
    }
}
