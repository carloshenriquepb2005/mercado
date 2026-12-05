package br.com.mercado.precificacao.core.service;

import br.com.mercado.precificacao.core.exception.DadosLicencaInvalidosException;
import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.model.Licenca;
import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.model.TipoLicenca;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static br.com.mercado.precificacao.core.service.LicencaTestSupport.AGORA;
import static br.com.mercado.precificacao.core.service.LicencaTestSupport.CNPJ;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LicencaServiceTest {
    private static final long DIA = 86_400;
    private final LicencaTestSupport suporte = new LicencaTestSupport();
    private final LicencaService service = suporte.service();

    @Test
    void deveRecusarChavePublicaInvalida() {
        assertThrows(IllegalArgumentException.class, () -> new LicencaService("nao-e-base64!"));
        assertThrows(IllegalArgumentException.class, () -> new LicencaService("AAAA"));
    }

    @Test
    void deveCalcularFingerprintEstavelSemExporAIdentificacao() {
        String fingerprint = service.calcularFingerprint("  GUID|BIOS  ");
        assertEquals(64, fingerprint.length());
        assertEquals(fingerprint, service.calcularFingerprint("GUID|BIOS"));
        assertFalse(fingerprint.contains("GUID"));
        assertFalse(fingerprint.equals(service.calcularFingerprint("OUTRA")));
        assertThrows(IllegalStateException.class, () -> service.calcularFingerprint(null));
        assertThrows(IllegalStateException.class, () -> service.calcularFingerprint("  "));
    }

    @Test
    void deveDecodificarTokenAssinado() {
        Licenca licenca = service.decodificar(suporte.tokenTeste());
        assertEquals(CNPJ, licenca.cnpj());
        assertEquals(TipoLicenca.TESTE, licenca.tipo());
        assertFalse(licenca.revogada());
        assertEquals(AGORA.minusSeconds(DIA), licenca.inicioTeste());
        assertEquals(AGORA.plusSeconds(29 * DIA), licenca.expiraEm());
        assertEquals(AGORA, licenca.emitidoEm());
        assertEquals(AGORA.plusSeconds(7 * DIA), licenca.validoAte());
        assertEquals(suporte.fingerprint(), licenca.fingerprintHash());
    }

    @Test
    void deveDecodificarLicencaPagaSemExpiracaoERevogada() {
        Licenca paga = service.decodificar(suporte.token("PAGA", "REVOGADA", AGORA, null, AGORA,
                AGORA.plusSeconds(DIA), "fp"));
        assertEquals(TipoLicenca.PAGA, paga.tipo());
        assertNull(paga.expiraEm());
        assertTrue(paga.revogada());
    }

    @Test
    void deveRejeitarTokenAdulteradoOuMalFormado() {
        String valido = suporte.tokenTeste();
        String[] partes = valido.split("\\.");
        String outroPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "v1|99999999000191|PAGA|ATIVA|0||0|9999999999|fp".getBytes(StandardCharsets.UTF_8));
        String outraChave = LicencaTestSupport.assinar("v1|" + CNPJ + "|PAGA|ATIVA|0||0|9999999999|fp",
                LicencaTestSupport.gerarPar().getPrivate());

        for (String token : new String[]{null, "", "semponto", valido + ".extra", outroPayload + "." + partes[1],
                partes[0] + ".@@@", "@@@." + partes[1], outraChave,
                suporte.assinar("v2|" + CNPJ + "|TESTE|ATIVA|0||0|0|fp"),
                suporte.assinar("v1|" + CNPJ + "|TESTE|ATIVA|0||0|0"),
                suporte.assinar("v1| |TESTE|ATIVA|0||0|0|fp"),
                suporte.assinar("v1|" + CNPJ + "|TESTE|ATIVA|0||0|0| "),
                suporte.assinar("v1|" + CNPJ + "|GRATIS|ATIVA|0||0|0|fp"),
                suporte.assinar("v1|" + CNPJ + "|TESTE|SUSPENSA|0||0|0|fp"),
                suporte.assinar("v1|" + CNPJ + "|TESTE|ATIVA|ontem||0|0|fp")}) {
            LicencaInvalidaException exception = assertThrows(LicencaInvalidaException.class,
                    () -> service.decodificar(token), String.valueOf(token));
            assertEquals(SituacaoLicenca.INVALIDA, exception.getSituacao());
        }
    }

    @Test
    void deveAceitarTokenDaMesmaMaquinaGuardandoOMaiorHorarioDeEmissao() {
        String token = suporte.tokenTeste();
        assertEquals(new LicencaArmazenada(token, AGORA), service.aceitar(token, suporte.fingerprint(), null));
        assertEquals(AGORA, service.aceitar(token, suporte.fingerprint(), AGORA.minusSeconds(60)).maiorEmitidoEm());
        assertEquals(AGORA.plusSeconds(60),
                service.aceitar(token, suporte.fingerprint(), AGORA.plusSeconds(60)).maiorEmitidoEm());

        LicencaInvalidaException exception = assertThrows(LicencaInvalidaException.class,
                () -> service.aceitar(token, "outra-maquina", null));
        assertEquals(SituacaoLicenca.INVALIDA, exception.getSituacao());
    }

    @Test
    void deveAvaliarTesteAtivoArredondandoDiasParaCima() {
        Licenca licenca = service.decodificar(suporte.tokenTeste());
        StatusLicenca status = service.avaliar(licenca, suporte.fingerprint(), AGORA.plusSeconds(DIA / 2), null);
        assertEquals(SituacaoLicenca.ATIVA, status.situacao());
        assertTrue(status.ativa());
        assertEquals(29L, status.diasRestantes());
        assertEquals("Período de teste ativo.", status.mensagem());
        assertEquals(CNPJ, status.cnpj());
        assertEquals(TipoLicenca.TESTE, status.tipo());
        assertEquals(licenca.validoAte(), status.validoAte());
    }

    @Test
    void deveAvaliarLicencaPagaSemExpiracao() {
        Licenca paga = service.decodificar(suporte.token("PAGA", "ATIVA", AGORA, null, AGORA,
                AGORA.plusSeconds(7 * DIA), suporte.fingerprint()));
        StatusLicenca status = service.avaliar(paga, suporte.fingerprint(), AGORA, AGORA);
        assertEquals(SituacaoLicenca.ATIVA, status.situacao());
        assertNull(status.diasRestantes());
        assertEquals("Licença ativa.", status.mensagem());
    }

    @Test
    void deveBloquearOutraMaquinaELicencaRevogada() {
        Licenca licenca = service.decodificar(suporte.tokenTeste());
        assertEquals(SituacaoLicenca.INVALIDA, service.avaliar(licenca, "outra", AGORA, null).situacao());

        Licenca revogada = service.decodificar(suporte.token("TESTE", "REVOGADA", AGORA, AGORA.plusSeconds(DIA),
                AGORA, AGORA.plusSeconds(DIA), suporte.fingerprint()));
        StatusLicenca status = service.avaliar(revogada, suporte.fingerprint(), AGORA, null);
        assertEquals(SituacaoLicenca.REVOGADA, status.situacao());
        assertFalse(status.ativa());
    }

    @Test
    void deveDetectarRelogioAtrasadoComToleranciaDeCincoMinutos() {
        Licenca licenca = service.decodificar(suporte.tokenTeste());
        assertEquals(SituacaoLicenca.ATIVA,
                service.avaliar(licenca, suporte.fingerprint(), AGORA.minusSeconds(300), null).situacao());
        assertEquals(SituacaoLicenca.RELOGIO_INCONSISTENTE,
                service.avaliar(licenca, suporte.fingerprint(), AGORA.minusSeconds(301), null).situacao());
        // O maior horário já visto (guardado à parte) também conta, mesmo que o token seja mais antigo.
        assertEquals(SituacaoLicenca.RELOGIO_INCONSISTENTE, service.avaliar(licenca, suporte.fingerprint(),
                AGORA.plusSeconds(DIA), AGORA.plusSeconds(2 * DIA)).situacao());
    }

    @Test
    void deveExpirarTesteELicencaPaga() {
        Licenca teste = service.decodificar(suporte.tokenTeste());
        StatusLicenca expirado = service.avaliar(teste, suporte.fingerprint(), AGORA.plusSeconds(29 * DIA), null);
        assertEquals(SituacaoLicenca.EXPIRADA, expirado.situacao());
        assertEquals(0L, expirado.diasRestantes());
        assertTrue(expirado.mensagem().contains("período de teste terminou"));

        Licenca paga = service.decodificar(suporte.token("PAGA", "ATIVA", AGORA, AGORA.plusSeconds(DIA), AGORA,
                AGORA.plusSeconds(7 * DIA), suporte.fingerprint()));
        StatusLicenca pagaExpirada = service.avaliar(paga, suporte.fingerprint(), AGORA.plusSeconds(2 * DIA), null);
        assertEquals(SituacaoLicenca.EXPIRADA, pagaExpirada.situacao());
        assertTrue(pagaExpirada.mensagem().contains("renová-la"));
    }

    @Test
    void deveExigirRenovacaoDepoisDoAluguel() {
        Licenca licenca = service.decodificar(suporte.tokenTeste());
        assertEquals(SituacaoLicenca.ATIVA,
                service.avaliar(licenca, suporte.fingerprint(), AGORA.plusSeconds(7 * DIA), null).situacao());
        StatusLicenca status = service.avaliar(licenca, suporte.fingerprint(), AGORA.plusSeconds(7 * DIA + 1), null);
        assertEquals(SituacaoLicenca.RENOVACAO_PENDENTE, status.situacao());
        assertTrue(status.mensagem().contains("internet"));
    }

    @Test
    void deveMontarSituacoesSemLicenca() {
        StatusLicenca naoAtivada = service.naoAtivada();
        assertEquals(SituacaoLicenca.NAO_ATIVADA, naoAtivada.situacao());
        assertNull(naoAtivada.tipo());
        assertTrue(naoAtivada.mensagem().contains("ainda não foi ativada"));

        StatusLicenca invalida = service.invalida();
        assertEquals(SituacaoLicenca.INVALIDA, invalida.situacao());
        assertTrue(invalida.mensagem().contains("inválida"));
        assertTrue(service.avaliar(service.decodificar(suporte.tokenTeste()), suporte.fingerprint(),
                AGORA.minusSeconds(3600), null).mensagem().contains("relógio"));
        assertTrue(service.avaliar(service.decodificar(suporte.token("TESTE", "REVOGADA", AGORA, null, AGORA,
                AGORA, suporte.fingerprint())), suporte.fingerprint(), AGORA, null).mensagem().contains("bloqueada"));
    }

    @Test
    void deveRenovarSomenteDepoisDeSeisHorasOuComTokenInvalido() {
        String token = suporte.tokenTeste();
        assertFalse(service.deveRenovar(token, AGORA.plusSeconds(6 * 3600 - 1)));
        assertTrue(service.deveRenovar(token, AGORA.plusSeconds(6 * 3600)));
        assertTrue(service.deveRenovar("invalido", AGORA));
    }

    @Test
    void deveValidarCnpjNumericoEAlfanumerico() {
        assertEquals(CNPJ, service.validarCnpj("11.222.333/0001-81"));
        assertEquals(CNPJ, service.validarCnpj(" 11222333000181 "));
        assertEquals("12ABC34501DE35", service.validarCnpj("12.abc.345/01de-35"));

        for (String invalido : new String[]{null, "", "1122233300018", "11222333000182", "00000000000000",
                "12ABC34501DE36", "12ABC34501DEXX", "11222333000181x"}) {
            DadosLicencaInvalidosException exception = assertThrows(DadosLicencaInvalidosException.class,
                    () -> service.validarCnpj(invalido), String.valueOf(invalido));
            assertEquals("Informe um CNPJ válido.", exception.getMessage());
        }
    }

    @Test
    void deveValidarEmail() {
        assertEquals("contato@mercado.com.br", service.validarEmail("  Contato@Mercado.com.BR "));
        for (String invalido : new String[]{null, "", "sem-arroba", "a@b", "a b@c.com",
                "a".repeat(250) + "@b.com"}) {
            assertThrows(DadosLicencaInvalidosException.class, () -> service.validarEmail(invalido),
                    String.valueOf(invalido));
        }
    }

    @Test
    void relogioLocalAdiantadoNaoProlongaOTeste() {
        // O horário de emissão sempre vem do token: um relógio local adiantado não muda nada.
        Licenca licenca = service.decodificar(suporte.tokenTeste());
        Instant muitoDepois = AGORA.plusSeconds(365 * DIA);
        assertEquals(SituacaoLicenca.EXPIRADA,
                service.avaliar(licenca, suporte.fingerprint(), muitoDepois, null).situacao());
    }
}
