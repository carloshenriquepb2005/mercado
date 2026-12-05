package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.adapter.input.interceptor.ConfirmacaoLicencaLoginInterceptor;
import br.com.mercado.precificacao.adapter.input.interceptor.LicencaInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class LicencaWebConfiguration implements WebMvcConfigurer {
    /** Rotas que continuam abertas com a licença bloqueada, para o app conseguir ativá-la. */
    public static final String[] ROTAS_LIBERADAS = {"/api/licenca/**", "/api/configuracoes/conexao"};

    /** Rota em que a licença é confirmada no servidor de licenças antes da avaliação local. */
    public static final String ROTA_LOGIN = "/api/auth/login";

    private final ConfirmacaoLicencaLoginInterceptor confirmacaoLicencaLoginInterceptor;
    private final LicencaInterceptor licencaInterceptor;

    public LicencaWebConfiguration(ConfirmacaoLicencaLoginInterceptor confirmacaoLicencaLoginInterceptor,
                                   LicencaInterceptor licencaInterceptor) {
        this.confirmacaoLicencaLoginInterceptor = confirmacaoLicencaLoginInterceptor;
        this.licencaInterceptor = licencaInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // A ordem importa: primeiro confirma no servidor de licenças, depois avalia o token (já renovado).
        registry.addInterceptor(confirmacaoLicencaLoginInterceptor).addPathPatterns(ROTA_LOGIN);
        registry.addInterceptor(licencaInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(ROTAS_LIBERADAS);
    }
}
