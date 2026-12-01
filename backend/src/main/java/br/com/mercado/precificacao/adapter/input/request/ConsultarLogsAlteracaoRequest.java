package br.com.mercado.precificacao.adapter.input.request;

import br.com.mercado.precificacao.core.model.AcaoLog;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Credenciais do administrador mais filtros opcionais. Validação e padrões de período, hora, busca, página e
 * tamanho ficam no caso de uso.
 *
 * @param busca texto livre procurado no usuário, no código do produto e na descrição do produto
 */
public record ConsultarLogsAlteracaoRequest(
        @NotNull(message = "Informe as credenciais do administrador.")
        @Valid
        CredenciaisAdministradorRequest administrador,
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
