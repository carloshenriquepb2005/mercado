package br.com.mercado.precificacao.core.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;

/** Gera tokens de licença assinados com um par de chaves exclusivo dos testes. */
public final class LicencaTestSupport {
    public static final String MAQUINA = "GUID-DE-TESTE|BIOS-123|PLACA-456";
    public static final String CNPJ = "11222333000181";
    public static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");

    private final KeyPair par = gerarPar();
    private final LicencaService service = new LicencaService(chavePublica());

    public LicencaService service() {
        return service;
    }

    public String chavePublica() {
        return Base64.getEncoder().encodeToString(par.getPublic().getEncoded());
    }

    public String fingerprint() {
        return service.calcularFingerprint(MAQUINA);
    }

    /** Teste de 30 dias iniciado há 1 dia, emitido agora e válido por 7 dias. */
    public String tokenTeste() {
        return token("TESTE", "ATIVA", AGORA.minusSeconds(86_400), AGORA.plusSeconds(29 * 86_400L),
                AGORA, AGORA.plusSeconds(7 * 86_400L), fingerprint());
    }

    public String token(String tipo, String situacao, Instant inicio, Instant expira, Instant emitido,
                        Instant validoAte, String fingerprint) {
        return assinar(String.join("|", "v1", CNPJ, tipo, situacao, segundos(inicio),
                expira == null ? "" : segundos(expira), segundos(emitido), segundos(validoAte), fingerprint));
    }

    public String assinar(String payload) {
        return assinar(payload, par.getPrivate());
    }

    public static String assinar(String payload, PrivateKey chave) {
        try {
            String parte = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
            Signature assinatura = Signature.getInstance("Ed25519");
            assinatura.initSign(chave);
            assinatura.update(parte.getBytes(StandardCharsets.US_ASCII));
            return parte + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(assinatura.sign());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static KeyPair gerarPar() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String segundos(Instant instante) {
        return Long.toString(instante.getEpochSecond());
    }
}
