package br.com.mercado.precificacao.adapter.input.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Sem campos de filtro: o histórico é sempre o do usuário autenticado. */
public record ConsultarHistoricoPessoalRequest(
        @NotNull(message = "Informe as credenciais do usuário.")
        @Valid
        CredenciaisUsuarioRequest usuario,
        Integer pagina,
        Integer tamanho
) {
}
