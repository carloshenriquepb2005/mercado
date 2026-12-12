package br.com.mercado.precificacao.util;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.io.UncheckedIOException;
import java.nio.file.AccessDeniedException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.SQLTransientConnectionException;

import static org.assertj.core.api.Assertions.assertThat;

class LogSeguroTest {
    @Test
    void detalhesDoBancoDevemTrazerCausaSqlStateECodigoSemOValorDaMensagem() {
        // Arrange
        var driver = new SQLIntegrityConstraintViolationException("Duplicate entry 'maria' for key 'NOME'",
                "23000", 1062);
        var erro = new DataIntegrityViolationException("could not execute statement [insert ... 'maria']", driver);

        // Act
        String detalhes = LogSeguro.detalhesBanco(erro);

        // Assert
        assertThat(detalhes).contains("causa=java.sql.SQLIntegrityConstraintViolationException",
                "sqlState=23000", "codigoErro=1062");
        assertThat(detalhes).doesNotContain("maria").doesNotContain("Duplicate");
    }

    @Test
    void detalhesDoBancoDevemManterOsContadoresDoPoolEsgotado() {
        var pool = new SQLTransientConnectionException(
                "HikariPool-1 - Connection is not available, request timed out after 5011ms "
                        + "(total=5, active=5, idle=0, waiting=12)");

        String detalhes = LogSeguro.detalhesBanco(new RuntimeException("Unable to acquire JDBC Connection", pool));

        assertThat(detalhes).contains("pool=[HikariPool-1 - Connection is not available",
                "total=5, active=5, idle=0, waiting=12");
    }

    @Test
    void detalhesDoBancoNaoDevemTrazerMensagemDeConexaoQueNaoSejaDoPool() {
        var driver = new SQLTransientConnectionException("Access denied for user 'maria'@'10.0.0.5'", "28000", 1045);

        String detalhes = LogSeguro.detalhesBanco(driver);

        assertThat(detalhes).contains("sqlState=28000", "codigoErro=1045").doesNotContain("maria", "10.0.0.5");
    }

    @Test
    void detalhesDoBancoDevemFuncionarSemExcecaoSql() {
        assertThat(LogSeguro.detalhesBanco(new IllegalStateException("x")))
                .isEqualTo("causa=java.lang.IllegalStateException");
    }

    @Test
    void resumoDeveListarSoAsClassesDaCadeiaEOCaminhoDoArquivo() {
        var acesso = new AccessDeniedException("C:\\ProgramData\\App\\licenca.dat.tmp",
                "C:\\ProgramData\\App\\licenca.dat", "segredo no texto");
        var erro = new UncheckedIOException("Não foi possível gravar o arquivo de licença.",
                new java.io.IOException("cnpj 12345678000190", acesso));

        String resumo = LogSeguro.resumo(erro);

        assertThat(resumo).contains("java.io.UncheckedIOException <- java.io.IOException <- "
                        + "java.nio.file.AccessDeniedException arquivo=C:\\ProgramData\\App\\licenca.dat.tmp "
                        + "destino=C:\\ProgramData\\App\\licenca.dat");
        assertThat(resumo).doesNotContain("12345678000190").doesNotContain("segredo").doesNotContain("Não foi");
    }

    @Test
    void semMensagensDevePreservarCausasEStackTraceSemOTextoOriginal() {
        // Arrange
        var causa = new NumberFormatException("For input string: \"senha123\"");
        var erro = new IllegalStateException("usuario=maria senha=senha123", causa);

        // Act
        Throwable copia = LogSeguro.semMensagens(erro);

        // Assert
        assertThat(copia.getMessage()).isEqualTo("java.lang.IllegalStateException (mensagem omitida)");
        assertThat(copia.getCause().getMessage()).isEqualTo("java.lang.NumberFormatException (mensagem omitida)");
        assertThat(copia.getStackTrace()).isEqualTo(erro.getStackTrace());
        assertThat(copia.getCause().getStackTrace()).isEqualTo(causa.getStackTrace());
    }

    @Test
    void enderecoDoBancoDeveTrazerSoHostPortaEBase() {
        assertThat(LogSeguro.enderecoBanco("jdbc:mysql://192.168.0.10:3306/mercado?useSSL=false&serverTimezone=UTC"))
                .isEqualTo("192.168.0.10:3306/mercado");
        assertThat(LogSeguro.enderecoBanco("jdbc:mysql://localhost/mercado")).isEqualTo("localhost/mercado");
        assertThat(LogSeguro.enderecoBanco("jdbc:mysql://servidor:3306")).isEqualTo("servidor:3306");
    }

    @Test
    void enderecoDoBancoNaoDeveVazarCredenciaisDaUrl() {
        assertThat(LogSeguro.enderecoBanco("jdbc:mysql://maria:s3nh4@10.0.0.5:3306/mercado?user=root&password=x"))
                .isEqualTo("10.0.0.5:3306/mercado")
                .doesNotContain("maria", "s3nh4", "root", "password");
        assertThat(LogSeguro.enderecoBanco("jdbc:mysql://10.0.0.5/mercado;user=root;password=segredo"))
                .isEqualTo("10.0.0.5/mercado");
        // Senha com '/' antes do '@' sai junto com o usuário.
        assertThat(LogSeguro.enderecoBanco("jdbc:mysql://maria:segredo/x@10.0.0.5/mercado"))
                .isEqualTo("10.0.0.5/mercado");
        // Senha com '@' na query string não pode deixar sobrar nem um pedaço dela.
        assertThat(LogSeguro.enderecoBanco("jdbc:mysql://10.0.0.5:3306/mercado?user=a@b.com&password=p@ss"))
                .isEqualTo("10.0.0.5:3306/mercado");
    }

    @Test
    void enderecoDoBancoDeveOmitirInteiroQualquerFormaQueMisturaCredenciais() {
        for (String url : new String[] {
                "jdbc:mysql://(host=10.0.0.5,port=3306,user=root,password=segredo)/mercado",
                "jdbc:mysql://maria:pa/ss?w@rd@10.0.0.5:3306/mercado",
                "jdbc:mysql:///mercado",
                "jdbc:mysql://10.0.0.5/merc ado"}) {
            assertThat(LogSeguro.enderecoBanco(url)).as(url).isEqualTo("formato não reconhecido (omitido)");
        }
    }

    @Test
    void enderecoDoBancoDeveTratarValorAusenteOuDesconhecido() {
        assertThat(LogSeguro.enderecoBanco(null)).isEqualTo("não configurado");
        assertThat(LogSeguro.enderecoBanco("  ")).isEqualTo("não configurado");
        assertThat(LogSeguro.enderecoBanco("mysql:senha=segredo")).isEqualTo("formato não reconhecido (omitido)");
    }

    @Test
    void semMensagensNaoDeveEntrarEmLacoComCausaCircular() {
        var a = new RuntimeException("a");
        var b = new RuntimeException("b", a);
        a.initCause(b);

        assertThat(LogSeguro.semMensagens(a)).isNotNull();
        assertThat(LogSeguro.resumo(a)).isEqualTo("java.lang.RuntimeException <- java.lang.RuntimeException");
    }
}
