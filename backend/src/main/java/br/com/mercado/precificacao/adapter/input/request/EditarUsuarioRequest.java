package br.com.mercado.precificacao.adapter.input.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record EditarUsuarioRequest(
        String senha,
        Integer perfil,
        @NotNull(message = "Informe as credenciais do administrador.")
        @Valid
        CredenciaisAdministradorRequest administrador
) {
    @Override
    public String toString() {
        return "EditarUsuarioRequest[senha=***, perfil=" + perfil + "]";
    }
}
