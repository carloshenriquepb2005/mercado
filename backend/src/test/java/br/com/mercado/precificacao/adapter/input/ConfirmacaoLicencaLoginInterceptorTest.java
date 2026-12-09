package br.com.mercado.precificacao.adapter.input;

import br.com.mercado.precificacao.adapter.config.LicencaWebConfiguration;
import br.com.mercado.precificacao.adapter.exception.GlobalExceptionHandler;
import br.com.mercado.precificacao.adapter.input.controller.AuthController;
import br.com.mercado.precificacao.adapter.input.interceptor.ConfirmacaoLicencaLoginInterceptor;
import br.com.mercado.precificacao.adapter.input.interceptor.LicencaInterceptor;
import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.model.ResultadoConfirmacaoLicenca;
import br.com.mercado.precificacao.core.model.SituacaoLicenca;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ConfirmarLicencaNoLoginInputPort;
import br.com.mercado.precificacao.port.input.ExigirLicencaAtivaInputPort;
import br.com.mercado.precificacao.port.input.RegistrarLoginInputPort;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.handler.MappedInterceptor;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConfirmacaoLicencaLoginInterceptorTest {
    private static final String LOGIN = "{\"username\":\"Carlos\",\"password\":\"senha\"}";

    private final ConfirmarLicencaNoLoginInputPort confirmar = mock(ConfirmarLicencaNoLoginInputPort.class);
    private final ConfirmacaoLicencaLoginInterceptor interceptor = new ConfirmacaoLicencaLoginInterceptor(confirmar);

    @Test
    void deveRecusarOLoginQuandoAConfirmacaoTrazOBloqueioFeitoNoPainel() throws Exception {
        AtomicBoolean bloqueadaNoServidor = new AtomicBoolean(false);
        ExigirLicencaAtivaInputPort exigir = mock(ExigirLicencaAtivaInputPort.class);
        AutenticarUsuarioInputPort autenticar = mock(AutenticarUsuarioInputPort.class);
        when(autenticar.executar("Carlos", "senha")).thenReturn(new Usuario(7L, "Carlos", 3));
        when(confirmar.executar()).thenAnswer(invocacao -> {
            bloqueadaNoServidor.set(true);
            return ResultadoConfirmacaoLicenca.CONFIRMADA;
        });
        doAnswer(invocacao -> {
            if (bloqueadaNoServidor.get()) {
                throw new LicencaInvalidaException(SituacaoLicenca.REVOGADA, "A licença foi bloqueada.");
            }
            return null;
        }).when(exigir).executar();
        // Mesma ordem de LicencaWebConfiguration: confirma no login e depois avalia o token.
        RegistrarLoginInputPort registrarLogin = mock(RegistrarLoginInputPort.class);
        MockMvc api = MockMvcBuilders.standaloneSetup(new AuthController(autenticar, registrarLogin))
                .addMappedInterceptors(new String[]{LicencaWebConfiguration.ROTA_LOGIN}, interceptor)
                .addInterceptors(new LicencaInterceptor(exigir))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        api.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("LICENCA_INVALIDA"))
                .andExpect(jsonPath("$.message").value("A licença foi bloqueada."));
        verify(autenticar, never()).executar(any(), any());
        verify(registrarLogin, never()).executar();
    }

    @Test
    void deveSeguirParaOLoginEmQualquerResultadoDaConfirmacao() throws Exception {
        for (ResultadoConfirmacaoLicenca resultado : ResultadoConfirmacaoLicenca.values()) {
            when(confirmar.executar()).thenReturn(resultado);
            assertThat(interceptor.preHandle(new MockHttpServletRequest("POST", "/api/auth/login"),
                    new MockHttpServletResponse(), new Object())).isTrue();
        }
    }

    @Test
    void naoDeveConfirmarNoPreflightDeCors() throws Exception {
        MockHttpServletRequest preflight = new MockHttpServletRequest("OPTIONS", "/api/auth/login");
        preflight.addHeader("Origin", "http://localhost:8100");
        preflight.addHeader("Access-Control-Request-Method", "POST");

        assertThat(interceptor.preHandle(preflight, new MockHttpServletResponse(), new Object())).isTrue();
        verify(confirmar, never()).executar();
    }

    @Test
    void configuracaoDeveConfirmarSomenteNoLoginEAntesDaAvaliacaoDaLicenca() {
        LicencaInterceptor licencaInterceptor = new LicencaInterceptor(mock(ExigirLicencaAtivaInputPort.class));
        RegistroInspecionavel registro = new RegistroInspecionavel();
        new LicencaWebConfiguration(interceptor, licencaInterceptor).addInterceptors(registro);

        List<MappedInterceptor> mapeados = registro.mapeados();
        assertThat(mapeados).hasSize(2);
        assertThat(mapeados.get(0).getInterceptor()).isSameAs(interceptor);
        assertThat(mapeados.get(1).getInterceptor()).isSameAs(licencaInterceptor);
        assertThat(mapeados.get(0).getIncludePathPatterns()).containsExactly("/api/auth/login");
        assertThat(mapeados.get(1).getIncludePathPatterns()).containsExactly("/api/**");
    }

    private static final class RegistroInspecionavel extends InterceptorRegistry {
        List<MappedInterceptor> mapeados() {
            return getInterceptors().stream().map(MappedInterceptor.class::cast).toList();
        }
    }
}
