package br.com.mercado.precificacao.adapter.input.interceptor;

import br.com.mercado.precificacao.port.input.ExigirLicencaAtivaInputPort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Bloqueia a API quando a licença não está ativa. A exceção lançada pelo caso de uso vira
 * 403 LICENCA_INVALIDA no GlobalExceptionHandler, já com os cabeçalhos de CORS aplicados.
 */
@Component
public class LicencaInterceptor implements HandlerInterceptor {
    private final ExigirLicencaAtivaInputPort exigirLicencaAtivaInputPort;

    public LicencaInterceptor(ExigirLicencaAtivaInputPort exigirLicencaAtivaInputPort) {
        this.exigirLicencaAtivaInputPort = exigirLicencaAtivaInputPort;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        exigirLicencaAtivaInputPort.executar();
        return true;
    }
}
