package br.com.mercado.precificacao.adapter.input.filter;

import br.com.mercado.precificacao.util.ContextoLog;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Uma linha de log por chamada da API, escrita no fim dela, com tudo o que o suporte precisa para achar um problema:
 * método, rota, status, código do erro devolvido, tempo e o {@code codigo} do usuário autenticado.
 *
 * <p>Exemplo: {@code Requisição PATCH /api/produtos/950 -> 409 em 18 ms erro=PRECO_ALTERADO usuario=77}.
 *
 * <p>Nunca entram a query string, o corpo, os cabeçalhos nem o nome do usuário. O nível sobe para {@code WARN} em
 * respostas 5xx, em 401/403 (credenciais ou licença recusadas) e em chamadas mais lentas que o limite configurado
 * ({@code app.log.requisicao-lenta-ms}); o pré-voo do CORS fica em {@code DEBUG}.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AcessoLogFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(AcessoLogFilter.class);
    private static final String PREFIXO_API = "/api/";
    private static final int TAMANHO_MAXIMO_ROTA = 200;

    private final long limiteRequisicaoLentaMs;

    public AcessoLogFilter(@Value("${app.log.requisicao-lenta-ms:2000}") long limiteRequisicaoLentaMs) {
        this.limiteRequisicaoLentaMs = limiteRequisicaoLentaMs;
    }

    /** Só a API: o /actuator/health é consultado a toda hora pelo status do serviço e não vale uma linha. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(PREFIXO_API);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long inicio = System.nanoTime();
        boolean falhaNaoTratada = true;
        try {
            chain.doFilter(request, response);
            falhaNaoTratada = false;
        } finally {
            registrar(request, falhaNaoTratada ? 500 : response.getStatus(),
                    (System.nanoTime() - inicio) / 1_000_000, falhaNaoTratada);
        }
    }

    private void registrar(HttpServletRequest request, int status, long milissegundos, boolean falhaNaoTratada) {
        boolean lenta = milissegundos >= limiteRequisicaoLentaMs;
        StringBuilder linha = new StringBuilder("Requisição ").append(request.getMethod()).append(' ')
                .append(rota(request)).append(" -> ").append(status).append(" em ").append(milissegundos)
                .append(" ms");
        Object codigoErro = request.getAttribute(ContextoLog.CODIGO_ERRO);
        if (codigoErro != null) {
            linha.append(" erro=").append(codigoErro);
        }
        String usuario = MDC.get(ContextoLog.USUARIO_CODIGO);
        if (usuario != null) {
            linha.append(" usuario=").append(usuario);
        }
        if (falhaNaoTratada) {
            linha.append(" (falha não tratada)");
        }
        if (lenta) {
            linha.append(" [LENTA]");
        }

        if ("OPTIONS".equals(request.getMethod())) {
            log.debug("{}", linha);
        } else if (status >= 500 || status == 401 || status == 403 || lenta) {
            log.warn("{}", linha);
        } else {
            log.info("{}", linha);
        }
    }

    /** Só o caminho (sem query string) e limitado, para uma rota gigante não encher o arquivo. */
    private static String rota(HttpServletRequest request) {
        String rota = request.getRequestURI();
        return rota.length() <= TAMANHO_MAXIMO_ROTA ? rota : rota.substring(0, TAMANHO_MAXIMO_ROTA) + "...";
    }
}
