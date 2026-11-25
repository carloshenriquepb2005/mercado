package br.com.mercado.precificacao.core.model;

public record NovoUsuario(String nome, String senha, int perfil) {
    @Override
    public String toString() {
        return "NovoUsuario[nome=" + nome + ", senha=***, perfil=" + perfil + "]";
    }
}
