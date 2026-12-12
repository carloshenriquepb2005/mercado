package br.com.mercado.precificacao.adapter.input.filter;

import br.com.mercado.precificacao.util.ContextoLog;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Dá um identificador curto a cada requisição para seguir todas as linhas de log dela (campo {@code requestId} no
 * padrão do arquivo de log) e o devolve no cabeçalho {@code X-Request-Id}, para o suporte localizar o erro que o
 * usuário viu. O valor é sempre gerado aqui: um identificador vindo do cliente poderia forjar linhas no log.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {
    public static final String CHAVE_MDC = ContextoLog.REQUEST_ID;
    public static final String CABECALHO = "X-Request-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        MDC.put(CHAVE_MDC, requestId);
        response.setHeader(CABECALHO, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            // As threads do Tomcat são reaproveitadas: nada da requisição pode vazar para a próxima.
            MDC.remove(CHAVE_MDC);
            MDC.remove(ContextoLog.USUARIO_CODIGO);
        }
    }
}
