package br.com.mercado.precificacao.core.model;

import java.time.LocalDateTime;

/**
 * Filtro de logs já validado e normalizado por {@code LogAlteracaoService}. Campos nulos não filtram.
 *
 * @param inicio limite inferior inclusivo de {@code DATA_HORA}
 * @param fimExclusivo limite superior exclusivo de {@code DATA_HORA}
 * @param usuario nome exato do usuário (usado somente pelo histórico pessoal, nunca vem da requisição)
 * @param busca texto livre procurado (parcial, sem diferenciar maiúsculas) no usuário, no código e na descrição
 */
public record FiltroLogs(
        LocalDateTime inicio,
        LocalDateTime fimExclusivo,
        String usuario,
        String busca,
        AcaoLog acao,
        int pagina,
        int tamanho
) {
}
