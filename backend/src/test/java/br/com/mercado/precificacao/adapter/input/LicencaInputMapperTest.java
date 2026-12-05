package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.input.mapper.LicencaInputMapper;
import br.com.mercado.precificacao.adapter.input.response.LicencaStatusResponse;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.model.TipoLicenca;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LicencaInputMapperTest {
    private final LicencaInputMapper mapper = new LicencaInputMapper();

    @Test
    void deveConverterHorariosParaOFusoDeSaoPaulo() {
        LicencaStatusResponse response = mapper.toResponse(new StatusLicenca(SituacaoLicenca.ATIVA,
                TipoLicenca.PAGA, "11222333000181", Instant.parse("2027-01-02T03:00:00Z"), 3L,
                Instant.parse("2026-12-10T15:30:00Z"), "Licença ativa."));

        assertEquals("ATIVA", response.situacao());
        assertTrue(response.ativa());
        assertEquals("PAGA", response.tipo());
        assertEquals(OffsetDateTime.parse("2027-01-02T00:00:00-03:00"), response.expiraEm());
        assertEquals(OffsetDateTime.parse("2026-12-10T12:30:00-03:00"), response.validoAte());
        assertEquals(3L, response.diasRestantes());
    }

    @Test
    void deveManterNulosSemLicenca() {
        LicencaStatusResponse response = mapper.toResponse(new StatusLicenca(SituacaoLicenca.NAO_ATIVADA,
                null, null, null, null, null, "msg"));
        assertFalse(response.ativa());
        assertNull(response.tipo());
        assertNull(response.expiraEm());
        assertNull(response.validoAte());
    }
}
