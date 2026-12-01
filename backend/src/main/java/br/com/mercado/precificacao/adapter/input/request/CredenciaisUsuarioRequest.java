package br.com.mercado.precificacao.adapter.input.request;

/** Credenciais do usuário que realiza a operação (qualquer perfil); validadas a cada chamada. */
public record CredenciaisUsuarioRequest(String username, String password) {
    @Override
    public String toString() {
        return "CredenciaisUsuarioRequest[username=" + username + ", password=***]";
    }
}
