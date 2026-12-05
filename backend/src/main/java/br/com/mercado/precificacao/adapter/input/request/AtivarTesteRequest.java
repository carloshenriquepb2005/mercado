package br.com.mercado.precificacao.adapter.input.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record AtivarTesteRequest(
        String cnpj,
        String email,
        @NotNull(message = "Informe as credenciais do administrador.")
        @Valid
        CredenciaisAdministradorRequest administrador
) {
}
