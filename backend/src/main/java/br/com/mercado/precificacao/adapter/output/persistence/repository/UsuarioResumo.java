package br.com.mercado.precificacao.adapter.output.persistence.repository;

/** Projeção de leitura que não seleciona SENHA. */
public interface UsuarioResumo {
    Long getCodigo();

    String getNome();

    Integer getPerfil();
}
