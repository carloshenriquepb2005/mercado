package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.core.exception.LicencaRecusadaException;
import br.com.mercado.precificacao.core.exception.ServidorLicencaIndisponivelException;
import br.com.mercado.precificacao.core.model.SolicitacaoTeste;
import br.com.mercado.precificacao.port.output.ServidorLicencaOutputPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** Única chamada de saída para a internet do backend: o servidor de licenças (seção 18). */
@Component
public class ServidorLicencaHttpAdapter implements ServidorLicencaOutputPort {
    private static final String RECUSA_PADRAO = "O servidor de licenças recusou o pedido.";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final RestClient restClient;
    private final String versaoApp;

    @Autowired
    public ServidorLicencaHttpAdapter(RestClient.Builder builder,
                                      @Value("${app.licenca.servidor-url}") String servidorUrl,
                                      @Value("${app.versao}") String versaoApp) {
        this(builder.requestFactory(fabricaComTempoLimite()).baseUrl(servidorUrl).build(), versaoApp);
    }

    ServidorLicencaHttpAdapter(RestClient restClient, String versaoApp) {
        this.restClient = restClient;
        this.versaoApp = versaoApp;
    }

    @Override
    public String ativarTeste(SolicitacaoTeste solicitacao) {
        return enviar("/trial", Map.of(
                "cnpj", solicitacao.cnpj(),
                "email", solicitacao.email(),
                "fingerprintHash", solicitacao.fingerprintHash(),
                "versaoApp", versaoApp));
    }

    @Override
    public String renovar(String fingerprintHash, Map<LocalDate, Integer> loginsPorDia) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("fingerprintHash", fingerprintHash);
        corpo.put("versaoApp", versaoApp);
        if (!loginsPorDia.isEmpty()) {
            Map<String, Integer> logins = new HashMap<>();
            loginsPorDia.forEach((dia, total) -> logins.put(dia.toString(), total));
            corpo.put("logins", logins);
        }
        return enviar("/renovar", corpo);
    }

    private String enviar(String caminho, Map<String, ?> corpo) {
        RespostaToken resposta;
        try {
            resposta = restClient.post().uri(caminho)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(corpo)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        throw new LicencaRecusadaException(mensagem(response));
                    })
                    .body(RespostaToken.class);
        } catch (RestClientException | IllegalArgumentException exception) {
            throw new ServidorLicencaIndisponivelException();
        }
        if (resposta == null || resposta.token() == null || resposta.token().isBlank()) {
            throw new ServidorLicencaIndisponivelException();
        }
        return resposta.token();
    }

    private static String mensagem(ClientHttpResponse response) {
        try {
            String mensagem = JSON.readTree(response.getBody()).path("message").asText("");
            return mensagem.isBlank() ? RECUSA_PADRAO : mensagem;
        } catch (IOException exception) {
            return RECUSA_PADRAO;
        }
    }

    private static SimpleClientHttpRequestFactory fabricaComTempoLimite() {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(10));
        fabrica.setReadTimeout(Duration.ofSeconds(20));
        return fabrica;
    }

    record RespostaToken(String token) {
    }
}
