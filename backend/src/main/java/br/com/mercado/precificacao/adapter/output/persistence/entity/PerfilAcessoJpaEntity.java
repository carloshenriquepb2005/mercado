package br.com.mercado.precificacao.adapter.output.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "perfil_acesso")
public class PerfilAcessoJpaEntity {
    @Id
    @Column(name = "ID")
    private Integer id;

    @Column(name = "DESCRICAO", nullable = false, length = 45)
    private String descricao;

    protected PerfilAcessoJpaEntity() {
    }

    public PerfilAcessoJpaEntity(Integer id, String descricao) {
        this.id = id;
        this.descricao = descricao;
    }

    public Integer getId() { return id; }
    public String getDescricao() { return descricao; }
}
