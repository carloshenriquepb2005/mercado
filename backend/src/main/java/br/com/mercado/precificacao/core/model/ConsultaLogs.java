package br.com.mercado.precificacao.core.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Consulta de logs como o administrador a informa, ainda sem validação. Campos nulos não filtram.
 *
 * @param busca texto livre procurado no usuário, no código do produto e na descrição do produto
 * @param horaInicial hora (minuto) inicial; só vale junto com {@code dataInicial}. Sem hora, começa às 00:00
 * @param horaFinal hora (minuto) final, inclusiva; só vale junto com {@code dataFinal}. Sem hora, vai até o fim do dia
 */
public record ConsultaLogs(
        LocalDate dataInicial,
        LocalTime horaInicial,
        LocalDate dataFinal,
        LocalTime horaFinal,
        String busca,
        AcaoLog acao,
        Integer pagina,
        Integer tamanho
) {
}
