package br.com.mercado.precificacao.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** A API roda na rede local do mercado: a documentação interativa e o contrato não podem ficar expostos. */
class ConfiguracaoSwaggerTest {
    @Test
    void deveManterDesativadosATelaDoSwaggerEOContratoOpenApi() {
        Properties base = carregar("application.yml");

        assertThat(base.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
        assertThat(base.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
    }

    @Test
    void osPerfisNaoDevemReativarADocumentacao() {
        for (String arquivo : new String[] {"application-dev.yml", "application-prod.yml"}) {
            assertThat(carregar(arquivo).stringPropertyNames()).as(arquivo)
                    .noneMatch(chave -> chave.startsWith("springdoc."));
        }
    }

    private static Properties carregar(String arquivo) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource(arquivo));
        return yaml.getObject();
    }
}
