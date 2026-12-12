package br.com.mercado.precificacao.util;

import java.nio.file.FileSystemException;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Monta o que pode ser registrado de uma falha sem expor dados. A mensagem de uma exceção pode trazer valores
 * digitados ou lidos do banco (ex.: {@code Duplicate entry 'maria' for key 'NOME'}, {@code For input string: "x"}),
 * então o log leva apenas nomes de classe, SQLState, código de erro do MySQL e, nos erros de arquivo, o caminho.
 */
public final class LogSeguro {
    private static final int PROFUNDIDADE_MAXIMA = 10;
    private static final String PREFIXO_POOL = "HikariPool-";
    private static final Pattern URL_JDBC = Pattern.compile("^jdbc:[a-z0-9]+://(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOST_E_PORTA = Pattern.compile("^[A-Za-z0-9.\\-]+(:[0-9]{1,5})?$");
    private static final Pattern BASE = Pattern.compile("^[A-Za-z0-9_.\\-]*$");

    private LogSeguro() {
    }

    /**
     * Endereço do banco para o log de partida: só {@code host:porta/base}. A query string (onde ficam
     * {@code user=} e {@code password=}) e qualquer {@code usuario:senha@} são descartados.
     */
    public static String enderecoBanco(String urlJdbc) {
        if (urlJdbc == null || urlJdbc.isBlank()) {
            return "não configurado";
        }
        Matcher url = URL_JDBC.matcher(urlJdbc.trim());
        if (!url.matches()) {
            return "formato não reconhecido (omitido)";
        }
        // A query string (onde ficam user= e password=, com qualquer caractere) sai primeiro.
        String restante = url.group(1);
        int fimDoEndereco = indiceDoPrimeiro(restante, "?;#");
        if (fimDoEndereco >= 0) {
            restante = restante.substring(0, fimDoEndereco);
        }
        // Se sobrou "usuario:senha@", tudo até o último '@' sai.
        restante = restante.substring(restante.lastIndexOf('@') + 1);
        int barra = restante.indexOf('/');
        String host = barra < 0 ? restante : restante.substring(0, barra);
        String base = barra < 0 ? "" : restante.substring(barra + 1);
        // Conservador: só aparece o que tem cara de host[:porta]/base. Qualquer outra forma (credenciais no
        // endereço, formato "(host=a,user=b,...)") é omitida inteira em vez de arriscar mostrar um pedaço.
        if (!HOST_E_PORTA.matcher(host).matches() || !BASE.matcher(base).matches()) {
            return "formato não reconhecido (omitido)";
        }
        return base.isEmpty() ? host : host + "/" + base;
    }

    private static int indiceDoPrimeiro(String texto, String caracteres) {
        for (int i = 0; i < texto.length(); i++) {
            if (caracteres.indexOf(texto.charAt(i)) >= 0) {
                return i;
            }
        }
        return -1;
    }

    /** Falha de banco: causa raiz, SQLState e código de erro (e os contadores do pool, se esgotado). */
    public static String detalhesBanco(Throwable erro) {
        List<Throwable> cadeia = cadeia(erro);
        Throwable raiz = cadeia.get(cadeia.size() - 1);
        StringBuilder detalhes = new StringBuilder("causa=").append(raiz.getClass().getName());
        cadeia.stream().filter(SQLException.class::isInstance).map(SQLException.class::cast).findFirst()
                .ifPresent(sql -> detalhes.append(" sqlState=").append(sql.getSQLState())
                        .append(" codigoErro=").append(sql.getErrorCode()));
        // Só a mensagem do pool de conexões (ex.: "request timed out after 5011ms (total=5, active=5 ...)").
        cadeia.stream().filter(SQLTransientConnectionException.class::isInstance)
                .map(Throwable::getMessage)
                .filter(mensagem -> mensagem != null && mensagem.startsWith(PREFIXO_POOL))
                .findFirst().ifPresent(mensagem -> detalhes.append(" pool=[").append(mensagem).append(']'));
        return detalhes.toString();
    }

    /** Cadeia de causas só com nomes de classe, ex.: {@code UncheckedIOException <- AccessDeniedException}. */
    public static String resumo(Throwable erro) {
        List<String> nomes = new ArrayList<>();
        for (Throwable atual : cadeia(erro)) {
            nomes.add(descricao(atual));
        }
        return String.join(" <- ", nomes);
    }

    /**
     * Cópia da exceção com o mesmo stack trace e as mesmas causas, mas sem as mensagens originais. Serve para
     * registrar o rastro de um erro inesperado sem o texto que o acompanha.
     */
    public static Throwable semMensagens(Throwable erro) {
        return copiar(erro, 0);
    }

    private static Throwable copiar(Throwable original, int nivel) {
        Throwable causa = original.getCause();
        Throwable causaCopiada = causa == null || causa == original || nivel >= PROFUNDIDADE_MAXIMA
                ? null : copiar(causa, nivel + 1);
        ErroSemMensagem copia = new ErroSemMensagem(descricao(original) + " (mensagem omitida)", causaCopiada);
        copia.setStackTrace(original.getStackTrace());
        return copia;
    }

    private static String descricao(Throwable erro) {
        StringBuilder descricao = new StringBuilder(erro.getClass().getName());
        if (erro instanceof FileSystemException arquivo) {
            if (arquivo.getFile() != null) {
                descricao.append(" arquivo=").append(arquivo.getFile());
            }
            if (arquivo.getOtherFile() != null) {
                descricao.append(" destino=").append(arquivo.getOtherFile());
            }
        }
        return descricao.toString();
    }

    private static List<Throwable> cadeia(Throwable erro) {
        List<Throwable> cadeia = new ArrayList<>();
        Throwable atual = erro;
        while (atual != null && cadeia.size() < PROFUNDIDADE_MAXIMA && !cadeia.contains(atual)) {
            cadeia.add(atual);
            atual = atual.getCause();
        }
        return cadeia;
    }

    private static final class ErroSemMensagem extends RuntimeException {
        private ErroSemMensagem(String mensagem, Throwable causa) {
            super(mensagem, causa, false, true);
        }
    }
}
