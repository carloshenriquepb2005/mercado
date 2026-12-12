package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import br.com.mercado.precificacao.util.CapturaLog;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LicencaAgendamentoConfigurationTest {
    private final RenovarLicencaInputPort renovar = mock(RenovarLicencaInputPort.class);
    private final LicencaAgendamentoConfiguration configuracao = new LicencaAgendamentoConfiguration(renovar);

    @Test
    void deveRegistrarSoAsClassesEOCaminhoDoArquivoQuandoARenovacaoFalhar() {
        // Arrange
        var acesso = new AccessDeniedException("C:\\ProgramData\\PrecificacaoAPI\\licenca.dat.tmp",
                "C:\\ProgramData\\PrecificacaoAPI\\licenca.dat", "token eyJhbGciOi.segredo");
        when(renovar.executar(false)).thenThrow(new UncheckedIOException(
                "Não foi possível gravar a licença do CNPJ 12345678000190", new IOException("falha", acesso)));

        try (CapturaLog captura = CapturaLog.de(LicencaAgendamentoConfiguration.class)) {
            // Act
            configuracao.renovarLicenca();

            // Assert
            assertThat(captura.texto()).contains("Não foi possível renovar a licença agora",
                    "java.nio.file.AccessDeniedException arquivo=C:\\ProgramData\\PrecificacaoAPI\\licenca.dat.tmp");
            assertThat(captura.texto()).doesNotContain("12345678000190", "eyJhbGciOi", "segredo");
        }
    }

    @Test
    void deveRegistrarARenovacaoBemSucedida() {
        when(renovar.executar(false)).thenReturn(true);

        try (CapturaLog captura = CapturaLog.de(LicencaAgendamentoConfiguration.class)) {
            configuracao.renovarLicenca();

            assertThat(captura.texto()).contains("Licença renovada no servidor de licenças.");
        }
    }
}
