package br.com.mercado.precificacao.adapter.input.request;

public record CredenciaisAdministradorRequest(String username, String password) {
    @Override
    public String toString() {
        return "CredenciaisAdministradorRequest[username=" + username + ", password=***]";
    }
}
