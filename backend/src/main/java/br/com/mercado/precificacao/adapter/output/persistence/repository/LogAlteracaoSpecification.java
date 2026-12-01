package br.com.mercado.precificacao.adapter.output.persistence.repository;

import br.com.mercado.precificacao.adapter.output.persistence.entity.LogAlteracaoJpaEntity;
import br.com.mercado.precificacao.core.model.FiltroLogs;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Monta a consulta dinâmica dos logs: só os filtros informados entram no WHERE. */
public final class LogAlteracaoSpecification {
    private LogAlteracaoSpecification() {
    }

    public static Specification<LogAlteracaoJpaEntity> de(FiltroLogs filtro) {
        return (raiz, consulta, builder) -> {
            List<Predicate> condicoes = new ArrayList<>();
            if (filtro.inicio() != null) {
                condicoes.add(builder.greaterThanOrEqualTo(raiz.get("dataHora"), filtro.inicio()));
            }
            if (filtro.fimExclusivo() != null) {
                condicoes.add(builder.lessThan(raiz.get("dataHora"), filtro.fimExclusivo()));
            }
            if (filtro.usuario() != null) {
                condicoes.add(builder.equal(raiz.get("usuario"), filtro.usuario()));
            }
            if (filtro.busca() != null) {
                condicoes.add(buscaLivre(raiz, builder, filtro.busca()));
            }
            if (filtro.acao() != null) {
                condicoes.add(builder.equal(raiz.get("acao"), filtro.acao()));
            }
            return builder.and(condicoes.toArray(new Predicate[0]));
        };
    }

    /** Busca parcial, sem diferenciar maiúsculas, no usuário, no código do produto e na descrição do produto. */
    private static Predicate buscaLivre(Root<LogAlteracaoJpaEntity> raiz, CriteriaBuilder builder, String busca) {
        String padrao = "%" + escaparCuringas(busca.toLowerCase(Locale.ROOT)) + "%";
        return builder.or(
                builder.like(builder.lower(raiz.get("usuario")), padrao),
                builder.like(builder.lower(raiz.get("codigoProduto")), padrao),
                builder.like(builder.lower(raiz.get("descricaoProduto")), padrao));
    }

    /** Faz %, _ e \ digitados pelo usuário valerem como texto comum (o MySQL usa \ como escape padrão do LIKE). */
    private static String escaparCuringas(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
