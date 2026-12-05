package br.com.mercado.precificacao.core.service;

import br.com.mercado.precificacao.core.model.Licenca;
import br.com.mercado.precificacao.core.model.TipoLicenca;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Contrato com o servidor de licenças (servidor-licencas/test/api.test.ts): o Worker assina este
 * mesmo token com a chave privada de teste, e o backend precisa aceitá-lo. As chaves abaixo são
 * EXCLUSIVAS DOS TESTES; a chave de produção fica em BeanConfiguration.
 */
public class LicencaServiceContratoTest {
    public static final String CHAVE_PUBLICA_TESTE = "MCowBQYDK2VwAyEA1YteRxngkG8kXDy4f1gyzABO3hogLksf21N1GwPNZtU=";
    public static final String TOKEN_DO_WORKER =
            "djF8MTEyMjIzMzMwMDAxODF8VEVTVEV8QVRJVkF8MTc5NjI5OTIwMHwxNzk4ODkxMjAwfDE3OTYyOTkyMDB8MTc5"
                    + "NjkwNDAwMHxhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFh"
                    + ".1-uJ0OJhKPxegD1wk5rOURleIe01TmsrFnRf87mtG1JzOohewo0vnT7bp1CkOPg9bqkUMYMNjwLTwrLMS9eOBA";

    @Test
    void deveAceitarOTokenAssinadoPeloWorker() {
        Licenca licenca = new LicencaService(CHAVE_PUBLICA_TESTE).decodificar(TOKEN_DO_WORKER);
        assertEquals("11222333000181", licenca.cnpj());
        assertEquals(TipoLicenca.TESTE, licenca.tipo());
        assertFalse(licenca.revogada());
        assertEquals(Instant.ofEpochSecond(1_796_299_200L), licenca.inicioTeste());
        assertEquals(Instant.ofEpochSecond(1_798_891_200L), licenca.expiraEm());
        assertEquals(Instant.ofEpochSecond(1_796_299_200L), licenca.emitidoEm());
        assertEquals(Instant.ofEpochSecond(1_796_904_000L), licenca.validoAte());
        assertEquals("a".repeat(64), licenca.fingerprintHash());
    }
}
