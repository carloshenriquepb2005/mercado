package br.com.mercado.precificacao.config;

import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.service.LicencaService;
import br.com.mercado.precificacao.core.service.LicencaServiceContratoTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ChavePublicaLicencaTest {
    @Test
    void deveEmbutirUmaChaveDeProducaoValidaQueRecusaTokensDeTeste() {
        LicencaService producao = new LicencaService(BeanConfiguration.CHAVE_PUBLICA_LICENCA);
        assertThrows(LicencaInvalidaException.class,
                () -> producao.decodificar(LicencaServiceContratoTest.TOKEN_DO_WORKER));
    }
}
