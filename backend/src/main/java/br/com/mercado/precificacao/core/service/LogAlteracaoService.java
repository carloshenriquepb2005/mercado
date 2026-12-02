package br.com.mercado.precificacao.core.service;

import br.com.mercado.precificacao.core.model.AcaoLog;
import br.com.mercado.precificacao.core.model.ConsultaLogs;
import br.com.mercado.precificacao.core.model.EntradaEstoque;
import br.com.mercado.precificacao.core.model.FiltroLogs;
import br.com.mercado.precificacao.core.model.LogAlteracao;
import br.com.mercado.precificacao.core.model.NovaEntradaEstoque;
import br.com.mercado.precificacao.core.model.Produto;
import br.com.mercado.precificacao.core.model.Usuario;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public final class LogAlteracaoService {
    static final String TABELA_PRODUTOS = "produtos";
    static final String CAMPO_PRECO_UNITARIO = "PRECO_UNITARIO";
    static final String CAMPO_ESTOQUE_ATUAL = "ESTOQUE_ATUAL";
    static final String CAMPO_PRECO_CUSTO = "PRECO_CUSTO";
    static final String CAMPO_DATA_VENCIMENTO = "DATA_VENCIMENTO";

    private static final int CASAS_PRECO = 2;
    private static final int CASAS_ESTOQUE = 3;
    private static final int TAMANHO_PADRAO = 20;
    private static final int TAMANHO_MAXIMO = 50;
    private static final int BUSCA_MAXIMA = 60;

    /** Alteração de preço: uma linha, ou nenhuma quando o preço novo é igual ao atual. */
    public List<LogAlteracao> montarLogsPreco(Usuario usuario, Produto produto, BigDecimal novoPreco,
                                              LocalDateTime dataHora) {
        if (mesmoValor(produto.getPrecoVenda(), novoPreco)) {
            return List.of();
        }
        return List.of(linha(usuario, produto, AcaoLog.ALTERACAO_PRECO_APP, dataHora, CAMPO_PRECO_UNITARIO,
                formatar(produto.getPrecoVenda(), CASAS_PRECO), formatar(novoPreco, CASAS_PRECO)));
    }

    /**
     * Entrada no estoque: ESTOQUE_ATUAL sempre; PRECO_CUSTO somente se mudou; DATA_VENCIMENTO somente se
     * informada. O valor antigo do vencimento é nulo porque a coluna é somente de escrita no legado.
     */
    public List<LogAlteracao> montarLogsEntrada(Usuario usuario, Produto produto, EntradaEstoque resultado,
                                                NovaEntradaEstoque entrada, LocalDateTime dataHora) {
        List<LogAlteracao> logs = new ArrayList<>();
        logs.add(linha(usuario, produto, AcaoLog.ENTRADA_ESTOQUE_APP, dataHora, CAMPO_ESTOQUE_ATUAL,
                formatar(resultado.estoqueAnterior(), CASAS_ESTOQUE),
                formatar(resultado.estoqueAtual(), CASAS_ESTOQUE)));
        if (!mesmoValor(resultado.precoCustoAnterior(), resultado.precoCustoAtual())) {
            logs.add(linha(usuario, produto, AcaoLog.ENTRADA_ESTOQUE_APP, dataHora, CAMPO_PRECO_CUSTO,
                    formatar(resultado.precoCustoAnterior(), CASAS_PRECO),
                    formatar(resultado.precoCustoAtual(), CASAS_PRECO)));
        }
        if (entrada.dataVencimento() != null) {
            logs.add(linha(usuario, produto, AcaoLog.ENTRADA_ESTOQUE_APP, dataHora, CAMPO_DATA_VENCIMENTO,
                    null, entrada.dataVencimento().toString()));
        }
        return logs;
    }

    /**
     * Valida e normaliza a consulta do administrador: página 0 e tamanho 20 por padrão (máximo 50), busca sem
     * espaços nas pontas (até 60 caracteres) e período com hora. A hora exige a data correspondente. Sem hora
     * inicial o período começa às 00:00; sem hora final ele vai até o fim do dia final; com hora final, o minuto
     * informado é incluído.
     */
    public FiltroLogs montarFiltro(ConsultaLogs consulta) {
        return montar(consulta, null);
    }

    /**
     * Histórico pessoal: as mesmas regras de {@link #montarFiltro}, mas sempre restrito ao nome do usuário
     * autenticado. O nome vem da autenticação, nunca da requisição.
     */
    public FiltroLogs montarFiltroPessoal(String nomeUsuario, ConsultaLogs consulta) {
        return montar(consulta, nomeUsuario);
    }

    private static FiltroLogs montar(ConsultaLogs consulta, String usuario) {
        if (consulta.horaInicial() != null && consulta.dataInicial() == null) {
            throw new IllegalArgumentException("Informe a data inicial junto com a hora inicial.");
        }
        if (consulta.horaFinal() != null && consulta.dataFinal() == null) {
            throw new IllegalArgumentException("Informe a data final junto com a hora final.");
        }
        String busca = textoOuNulo(consulta.busca());
        if (busca != null && busca.length() > BUSCA_MAXIMA) {
            throw new IllegalArgumentException("A busca deve ter no máximo 60 caracteres.");
        }

        LocalDateTime inicio = consulta.dataInicial() == null ? null
                : consulta.dataInicial().atTime(minutos(consulta.horaInicial(), LocalTime.MIDNIGHT));
        LocalDateTime fimExclusivo = fimExclusivo(consulta);
        if (inicio != null && fimExclusivo != null && !inicio.isBefore(fimExclusivo)) {
            throw new IllegalArgumentException("O início do período não pode ser posterior ao fim.");
        }
        return filtro(inicio, fimExclusivo, usuario, busca, consulta.acao(), consulta.pagina(), consulta.tamanho());
    }

    private static FiltroLogs filtro(LocalDateTime inicio, LocalDateTime fimExclusivo, String usuario, String busca,
                                     AcaoLog acao, Integer paginaInformada, Integer tamanhoInformado) {
        int pagina = paginaInformada == null ? 0 : paginaInformada;
        int tamanho = tamanhoInformado == null ? TAMANHO_PADRAO : tamanhoInformado;
        if (pagina < 0) {
            throw new IllegalArgumentException("A página não pode ser negativa.");
        }
        if (tamanho < 1 || tamanho > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("O tamanho da página deve estar entre 1 e 50.");
        }
        return new FiltroLogs(inicio, fimExclusivo, usuario, busca, acao, pagina, tamanho);
    }

    private static LocalDateTime fimExclusivo(ConsultaLogs consulta) {
        if (consulta.dataFinal() == null) {
            return null;
        }
        return consulta.horaFinal() == null
                ? consulta.dataFinal().plusDays(1).atStartOfDay()
                : consulta.dataFinal().atTime(minutos(consulta.horaFinal(), LocalTime.MIDNIGHT)).plusMinutes(1);
    }

    private static LocalTime minutos(LocalTime hora, LocalTime padrao) {
        return (hora == null ? padrao : hora).truncatedTo(ChronoUnit.MINUTES);
    }

    private static LogAlteracao linha(Usuario usuario, Produto produto, AcaoLog acao, LocalDateTime dataHora,
                                      String campo, String valorAntigo, String valorNovo) {
        return new LogAlteracao(null, dataHora, usuario.nome(), TABELA_PRODUTOS, produto.getCodigoBarras(),
                produto.getDescricao(), acao, campo, valorAntigo, valorNovo);
    }

    private static boolean mesmoValor(BigDecimal anterior, BigDecimal atual) {
        if (anterior == null || atual == null) {
            return anterior == null && atual == null;
        }
        return anterior.compareTo(atual) == 0;
    }

    private static String formatar(BigDecimal valor, int casas) {
        return valor == null ? null : valor.setScale(casas, RoundingMode.HALF_UP).toPlainString();
    }

    private static String textoOuNulo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }
}
