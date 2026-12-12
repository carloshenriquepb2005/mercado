package br.com.mercado.precificacao.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** Trava a configuração de log que protege dados sensíveis e limita o espaço usado no PC do cliente. */
class ConfiguracaoLogTest {
    private final Properties propriedades = carregar("application.yml");

    @Test
    void naoDeveImprimirSqlNemAMensagemDoDriverDoHibernate() {
        assertThat(propriedades.getProperty("logging.level.org.hibernate.SQL")).isEqualTo("WARN");
        assertThat(propriedades.getProperty("logging.level.org.hibernate.engine.jdbc.spi.SqlExceptionHelper"))
                .isEqualTo("OFF");
        assertThat(propriedades.getProperty("spring.jpa.show-sql")).isIn(null, "false");
        assertThat(propriedades.getProperty("spring.jpa.properties.hibernate.format_sql")).isEqualTo("false");
    }

    @Test
    void deveGravarOArquivoEmUtf8ComIdDaRequisicao() {
        assertThat(propriedades.getProperty("logging.charset.file")).isEqualTo("UTF-8");
        assertThat(propriedades.getProperty("logging.pattern.correlation")).contains("%X{requestId");
    }

    @Test
    void deveSilenciarOInfoDaPartidaDoFrameworkSemEsconderAvisosNemOQueImporta() {
        for (String logger : new String[] {"org.hibernate", "org.apache.catalina", "org.apache.coyote",
                "org.springframework.data", "org.springframework.orm.jpa",
                "org.springframework.web.servlet.DispatcherServlet", "org.springframework.boot.web.servlet.context",
                "org.springframework.boot.actuate.endpoint.web"}) {
            assertThat(propriedades.getProperty("logging.level." + logger)).as(logger).isEqualTo("WARN");
        }
        // O que o suporte precisa ler continua em INFO: a aplicação, o Hikari e a porta do Tomcat.
        assertThat(propriedades.getProperty("logging.level.root")).isEqualTo("INFO");
        assertThat(propriedades.getProperty("logging.level.br.com.mercado.precificacao")).isEqualTo("INFO");
        assertThat(propriedades.stringPropertyNames()).noneMatch(chave -> chave.startsWith("logging.level.com.zaxxer"))
                .noneMatch(chave -> chave.contains("TomcatWebServer"));
    }

    @Test
    void deveMostrarUmTracoQuandoNaoHaRequisicaoEmAndamento() {
        assertThat(propriedades.getProperty("logging.pattern.correlation")).isEqualTo("[%X{requestId:--}] ");
    }

    @Test
    void deveManterSoOIndicadorDeBancoDoProjetoNoHealth() {
        assertThat(propriedades.getProperty("management.health.db.enabled")).isEqualTo("false");
        assertThat(propriedades.getProperty("management.endpoint.health.show-details")).isEqualTo("never");
    }

    @Test
    void deveDefinirOLimiteDeRequisicaoLenta() {
        assertThat(propriedades.getProperty("app.log.requisicao-lenta-ms")).isEqualTo("2000");
    }

    @Test
    void deveLimitarARetencaoDosArquivosDeLog() {
        assertThat(propriedades.getProperty("logging.logback.rollingpolicy.max-history")).isEqualTo("60");
        assertThat(propriedades.getProperty("logging.logback.rollingpolicy.max-file-size")).isEqualTo("10MB");
        assertThat(propriedades.getProperty("logging.logback.rollingpolicy.total-size-cap")).isEqualTo("300MB");
        assertThat(propriedades.getProperty("logging.logback.rollingpolicy.clean-history-on-start"))
                .isEqualTo("true");
    }

    @Test
    void osPerfisNaoDevemLigarSqlNemParametros() {
        for (String arquivo : new String[] {"application-dev.yml", "application-prod.yml"}) {
            Properties perfil = carregar(arquivo);
            assertThat(perfil.stringPropertyNames()).as(arquivo)
                    .noneMatch(chave -> chave.startsWith("logging.level.org.hibernate"));
            assertThat(perfil.getProperty("spring.jpa.show-sql")).as(arquivo).isIn(null, "false");
        }
    }

    private static Properties carregar(String arquivo) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource(arquivo));
        return yaml.getObject();
    }
}
