package br.com.mercado.precificacao.core.service;

import br.com.mercado.precificacao.core.exception.DadosLicencaInvalidosException;
import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.model.Licenca;
import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.model.TipoLicenca;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Regras da licença (seção 18 da especificação).
 *
 * <p>Formato do token: {@code base64url(payload) + "." + base64url(assinatura)}, em que a assinatura
 * Ed25519 cobre os bytes ASCII da primeira parte e o payload é o texto UTF-8
 * {@code v1|cnpj|tipo|situacao|inicioTeste|expiraEm|emitidoEm|validoAte|fingerprintHash}, com os
 * horários em segundos desde a época e expiraEm vazio quando a licença não expira.
 */
public final class LicencaService {
    private static final String VERSAO_TOKEN = "v1";
    private static final int CAMPOS_TOKEN = 9;
    private static final String ALGORITMO = "Ed25519";
    private static final Duration TOLERANCIA_RELOGIO = Duration.ofMinutes(5);
    private static final Duration INTERVALO_RENOVACAO = Duration.ofHours(6);
    private static final long SEGUNDOS_DIA = Duration.ofDays(1).toSeconds();
    private static final String PREFIXO_FINGERPRINT = "precificacao:maquina:v1:";
    private static final Pattern CNPJ = Pattern.compile("[0-9A-Z]{12}[0-9]{2}");
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final int EMAIL_MAXIMO = 254;
    private static final int[] PESOS_DV1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] PESOS_DV2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private final PublicKey chavePublica;

    /** @param chavePublicaBase64 chave pública Ed25519 em DER/SPKI, codificada em base64. */
    public LicencaService(String chavePublicaBase64) {
        this.chavePublica = criptografia(
                () -> KeyFactory.getInstance(ALGORITMO)
                        .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(chavePublicaBase64))),
                () -> new IllegalArgumentException("A chave pública de licença é inválida."));
    }

    public String calcularFingerprint(String identificacaoMaquina) {
        if (identificacaoMaquina == null || identificacaoMaquina.isBlank()) {
            throw new IllegalStateException("Não foi possível identificar esta máquina.");
        }
        byte[] dados = (PREFIXO_FINGERPRINT + identificacaoMaquina.trim()).getBytes(StandardCharsets.UTF_8);
        Supplier<RuntimeException> semSha256 = () -> new IllegalStateException("SHA-256 indisponível.");
        return HexFormat.of().formatHex(
                criptografia(() -> MessageDigest.getInstance("SHA-256").digest(dados), semSha256));
    }

    /** Confere a assinatura e decodifica o token; qualquer falha vira LicencaInvalidaException. */
    public Licenca decodificar(String token) {
        return criptografia(() -> {
            String[] partes = token == null ? new String[0] : token.split("\\.", -1);
            if (partes.length != 2) {
                throw new IllegalArgumentException("Formato de token inválido.");
            }
            Signature verificador = Signature.getInstance(ALGORITMO);
            verificador.initVerify(chavePublica);
            verificador.update(partes[0].getBytes(StandardCharsets.US_ASCII));
            if (!verificador.verify(Base64.getUrlDecoder().decode(partes[1]))) {
                throw new IllegalArgumentException("Assinatura inválida.");
            }
            return lerPayload(new String(Base64.getUrlDecoder().decode(partes[0]), StandardCharsets.UTF_8));
        }, this::excecaoInvalida);
    }

    /**
     * Aceita um token recém-recebido do servidor de licenças: confere a assinatura e a máquina e
     * calcula o maior horário de emissão já visto.
     */
    public LicencaArmazenada aceitar(String token, String fingerprintHash, Instant maiorEmitidoEmAnterior) {
        Licenca licenca = decodificar(token);
        if (!licenca.fingerprintHash().equals(fingerprintHash)) {
            throw new LicencaInvalidaException(SituacaoLicenca.INVALIDA,
                    "O servidor de licenças devolveu uma licença de outra máquina.");
        }
        return new LicencaArmazenada(token, maisRecente(licenca.emitidoEm(), maiorEmitidoEmAnterior));
    }

    public StatusLicenca avaliar(Licenca licenca, String fingerprintHash, Instant agora, Instant maiorEmitidoEm) {
        SituacaoLicenca situacao = situacao(licenca, fingerprintHash, agora,
                maisRecente(licenca.emitidoEm(), maiorEmitidoEm));
        return new StatusLicenca(situacao, licenca.tipo(), licenca.cnpj(), licenca.expiraEm(),
                diasRestantes(licenca.expiraEm(), agora), licenca.validoAte(), mensagem(situacao, licenca.tipo()));
    }

    public StatusLicenca naoAtivada() {
        return semLicenca(SituacaoLicenca.NAO_ATIVADA);
    }

    public StatusLicenca invalida() {
        return semLicenca(SituacaoLicenca.INVALIDA);
    }

    /** A renovação automática acontece quando a última emissão tem 6 horas ou mais (ou o token é inválido). */
    public boolean deveRenovar(String token, Instant agora) {
        try {
            return !agora.isBefore(decodificar(token).emitidoEm().plus(INTERVALO_RENOVACAO));
        } catch (LicencaInvalidaException exception) {
            return true;
        }
    }

    /** Aceita o CNPJ numérico e o alfanumérico (a partir de julho de 2026), com ou sem máscara. */
    public String validarCnpj(String cnpj) {
        String valor = cnpj == null ? "" : cnpj.replaceAll("[.\\-/\\s]", "").toUpperCase(Locale.ROOT);
        if (!CNPJ.matcher(valor).matches() || valor.chars().distinct().count() == 1
                || digitoVerificador(valor, PESOS_DV1) != valor.charAt(12) - '0'
                || digitoVerificador(valor, PESOS_DV2) != valor.charAt(13) - '0') {
            throw new DadosLicencaInvalidosException("Informe um CNPJ válido.");
        }
        return valor;
    }

    public String validarEmail(String email) {
        String valor = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (valor.length() > EMAIL_MAXIMO || !EMAIL.matcher(valor).matches()) {
            throw new DadosLicencaInvalidosException("Informe um e-mail válido.");
        }
        return valor;
    }

    private static SituacaoLicenca situacao(Licenca licenca, String fingerprintHash, Instant agora,
                                            Instant referenciaRelogio) {
        if (!licenca.fingerprintHash().equals(fingerprintHash)) {
            return SituacaoLicenca.INVALIDA;
        }
        if (licenca.revogada()) {
            return SituacaoLicenca.REVOGADA;
        }
        if (agora.plus(TOLERANCIA_RELOGIO).isBefore(referenciaRelogio)) {
            return SituacaoLicenca.RELOGIO_INCONSISTENTE;
        }
        if (licenca.expiraEm() != null && !agora.isBefore(licenca.expiraEm())) {
            return SituacaoLicenca.EXPIRADA;
        }
        if (agora.isAfter(licenca.validoAte())) {
            return SituacaoLicenca.RENOVACAO_PENDENTE;
        }
        return SituacaoLicenca.ATIVA;
    }

    private static Long diasRestantes(Instant expiraEm, Instant agora) {
        if (expiraEm == null) {
            return null;
        }
        long segundos = Math.max(0, Duration.between(agora, expiraEm).toSeconds());
        return (segundos + SEGUNDOS_DIA - 1) / SEGUNDOS_DIA;
    }

    private static String mensagem(SituacaoLicenca situacao, TipoLicenca tipo) {
        return switch (situacao) {
            case ATIVA -> tipo == TipoLicenca.TESTE ? "Período de teste ativo." : "Licença ativa.";
            case NAO_ATIVADA -> "A licença deste servidor ainda não foi ativada.";
            case EXPIRADA -> tipo == TipoLicenca.TESTE
                    ? "O período de teste terminou. Entre em contato para contratar a licença."
                    : "A licença expirou. Entre em contato para renová-la.";
            case REVOGADA -> "A licença deste servidor foi bloqueada. Entre em contato com o suporte.";
            case RENOVACAO_PENDENTE -> "A licença precisa ser confirmada pela internet. "
                    + "Verifique a conexão do servidor com a internet.";
            case RELOGIO_INCONSISTENTE -> "A data e a hora do servidor estão incorretas. "
                    + "Ajuste o relógio do computador.";
            case INVALIDA -> "A licença deste servidor é inválida. Ative a licença novamente.";
        };
    }

    private static StatusLicenca semLicenca(SituacaoLicenca situacao) {
        return new StatusLicenca(situacao, null, null, null, null, null, mensagem(situacao, null));
    }

    private static Licenca lerPayload(String payload) {
        String[] campos = payload.split("\\|", -1);
        if (campos.length != CAMPOS_TOKEN || !VERSAO_TOKEN.equals(campos[0])
                || campos[1].isBlank() || campos[8].isBlank()) {
            throw new IllegalArgumentException("Conteúdo de token inválido.");
        }
        return new Licenca(campos[1], TipoLicenca.valueOf(campos[2]), revogada(campos[3]),
                instante(campos[4]), campos[5].isEmpty() ? null : instante(campos[5]),
                instante(campos[6]), instante(campos[7]), campos[8]);
    }

    private static boolean revogada(String situacao) {
        if (!"ATIVA".equals(situacao) && !"REVOGADA".equals(situacao)) {
            throw new IllegalArgumentException("Situação de token inválida.");
        }
        return "REVOGADA".equals(situacao);
    }

    private static Instant instante(String segundos) {
        return Instant.ofEpochSecond(Long.parseLong(segundos));
    }

    private static Instant maisRecente(Instant a, Instant b) {
        return b == null || a.isAfter(b) ? a : b;
    }

    private static int digitoVerificador(String cnpj, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < pesos.length; i++) {
            soma += (cnpj.charAt(i) - '0') * pesos[i];
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private LicencaInvalidaException excecaoInvalida() {
        return new LicencaInvalidaException(SituacaoLicenca.INVALIDA, mensagem(SituacaoLicenca.INVALIDA, null));
    }

    @FunctionalInterface
    private interface OperacaoCriptografica<T> {
        T executar() throws GeneralSecurityException;
    }

    private static <T> T criptografia(OperacaoCriptografica<T> operacao, Supplier<RuntimeException> falha) {
        try {
            return operacao.executar();
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw falha.get();
        }
    }
}
