package br.com.mercado.precificacao.core.model;

import java.time.Instant;

/**
 * Conteúdo de um token de licença já com a assinatura conferida. Todos os horários vêm do servidor
 * de licenças; expiraEm nulo significa licença sem data de término.
 */
public record Licenca(
        String cnpj,
        TipoLicenca tipo,
        boolean revogada,
        Instant inicioTeste,
        Instant expiraEm,
        Instant emitidoEm,
        Instant validoAte,
        String fingerprintHash
) {
}
