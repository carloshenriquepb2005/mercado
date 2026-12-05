package br.com.mercado.precificacao.adapter.input.interceptor;

import br.com.mercado.precificacao.core.model.ResultadoConfirmacaoLicenca;
import br.com.mercado.precificacao.port.input.ConfirmarLicencaNoLoginInputPort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Registrado somente no login e antes do {@link LicencaInterceptor}: confirma a licença no servidor de
 * licenças para que um bloqueio feito no painel já recuse este login (403 LICENCA_INVALIDA).
 */
@Component
public class ConfirmacaoLicencaLoginInterceptor implements HandlerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(ConfirmacaoLicencaLoginInterceptor.class);
    private final ConfirmarLicencaNoLoginInputPort confirmarLicencaNoLoginInputPort;

    public ConfirmacaoLicencaLoginInterceptor(ConfirmarLicencaNoLoginInputPort confirmarLicencaNoLoginInputPort) {
        this.confirmarLicencaNoLoginInputPort = confirmarLicencaNoLoginInputPort;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }
        ResultadoConfirmacaoLicenca resultado = confirmarLicencaNoLoginInputPort.executar();
        if (resultado == ResultadoConfirmacaoLicenca.SEM_RESPOSTA || resultado == ResultadoConfirmacaoLicenca.FALHOU) {
            log.warn("Licença não confirmada no login ({}); vale a licença atual.", resultado);
        }
        return true;
    }
}
