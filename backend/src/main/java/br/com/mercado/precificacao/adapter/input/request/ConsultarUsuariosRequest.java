package br.com.mercado.precificacao.adapter.input.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record ConsultarUsuariosRequest(
        @NotNull(message = "Informe as credenciais do administrador.")
        @Valid
        CredenciaisAdministradorRequest administrador
) {
}
