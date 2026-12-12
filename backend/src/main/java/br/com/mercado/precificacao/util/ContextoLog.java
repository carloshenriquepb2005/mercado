package br.com.mercado.precificacao.util;

/**
 * Nomes usados para ligar as linhas de log de uma mesma requisição: chaves do MDC (aparecem no padrão do arquivo ou
 * na linha de acesso) e o atributo da requisição em que o handler de erros deixa o código do erro para o log de acesso.
 */
public final class ContextoLog {
    /** Identificador curto da requisição, escrito entre colchetes em todas as linhas dela. */
    public static final String REQUEST_ID = "requestId";

    /** {@code usuarios.CODIGO} de quem se autenticou na requisição. Nunca o nome nem a senha. */
    public static final String USUARIO_CODIGO = "usuarioCodigo";

    /** Atributo da requisição com o {@code code} do erro devolvido (ex.: {@code PRODUTO_NAO_ENCONTRADO}). */
    public static final String CODIGO_ERRO = ContextoLog.class.getName() + ".codigoErro";

    private ContextoLog() {
    }
}
