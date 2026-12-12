package br.com.mercado.precificacao.util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Captura o que um logger realmente escreve (mensagem já formatada e stack trace) para os testes provarem que
 * nenhum dado sensível chega ao arquivo de log.
 */
public final class CapturaLog implements AutoCloseable {
    private final Logger logger;
    private final Level nivelOriginal;
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    private CapturaLog(Class<?> classe, Level nivel) {
        this.logger = (Logger) LoggerFactory.getLogger(classe);
        this.nivelOriginal = logger.getLevel();
        logger.setLevel(nivel);
        appender.start();
        logger.addAppender(appender);
    }

    public static CapturaLog de(Class<?> classe) {
        return new CapturaLog(classe, Level.INFO);
    }

    /** Captura também as linhas abaixo de INFO (por exemplo, DEBUG). */
    public static CapturaLog de(Class<?> classe, Level nivel) {
        return new CapturaLog(classe, nivel);
    }

    public List<ILoggingEvent> eventos() {
        return appender.list;
    }

    /** Todas as linhas escritas, na ordem, com o stack trace de cada uma. */
    public String texto() {
        return appender.list.stream()
                .map(evento -> evento.getLevel() + " " + evento.getFormattedMessage()
                        + (evento.getThrowableProxy() == null
                        ? "" : "\n" + ThrowableProxyUtil.asString(evento.getThrowableProxy())))
                .collect(Collectors.joining("\n"));
    }

    @Override
    public void close() {
        logger.detachAppender(appender);
        logger.setLevel(nivelOriginal);
        appender.stop();
    }
}
