package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.adapter.input.interceptor.LicencaInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class LicencaWebConfiguration implements WebMvcConfigurer {
    /** Rotas que continuam abertas com a licença bloqueada, para o app conseguir ativá-la. */
    public static final String[] ROTAS_LIBERADAS = {"/api/licenca/**", "/api/configuracoes/conexao"};

    private final LicencaInterceptor licencaInterceptor;

    public LicencaWebConfiguration(LicencaInterceptor licencaInterceptor) {
        this.licencaInterceptor = licencaInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(licencaInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(ROTAS_LIBERADAS);
    }
}
