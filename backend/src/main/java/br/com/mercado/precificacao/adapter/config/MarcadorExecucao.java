package br.com.mercado.precificacao.adapter.config;

import br.com.mercado.precificacao.util.LogSeguro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.LongPredicate;

/**
 * Arquivo-marcador ao lado do log que diz "a API está (ou estava) rodando". É gravado quando a API fica pronta e
 * apagado no desligamento educado. Se ele ainda existir na próxima partida, a execução anterior terminou sem
 * registrar o encerramento: parada forçada pelo pacote ("3 - Parar", "4 - Reiniciar"), queda de energia ou falha.
 *
 * <p>Sem {@code logging.file.name} (log só no console) não há onde guardar o marcador e nada é feito.
 */
@Component
public class MarcadorExecucao {
    static final String NOME_ARQUIVO = "api-em-execucao.marker";

    private static final Logger log = LoggerFactory.getLogger(MarcadorExecucao.class);

    private final Path arquivo;
    private final Clock clock;
    private final LongPredicate processoExiste;

    @Autowired
    public MarcadorExecucao(@Value("${logging.file.name:}") String arquivoLog, Clock clock) {
        this(arquivoLog, clock, pid -> ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false));
    }

    MarcadorExecucao(String arquivoLog, Clock clock, LongPredicate processoExiste) {
        this.arquivo = arquivoLog == null || arquivoLog.isBlank()
                ? null : Path.of(arquivoLog).toAbsolutePath().resolveSibling(NOME_ARQUIVO);
        this.clock = clock;
        this.processoExiste = processoExiste;
    }

    /** A execução registrada no marcador, se ele existir e estiver legível. */
    public Optional<ExecucaoAnterior> lerAnterior() {
        if (arquivo == null || !Files.isRegularFile(arquivo)) {
            return Optional.empty();
        }
        try {
            long pid = -1;
            String inicio = "desconhecido";
            List<String> linhas = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
            for (String linha : linhas) {
                if (linha.startsWith("pid=")) {
                    pid = Long.parseLong(linha.substring(4).trim());
                } else if (linha.startsWith("inicio=")) {
                    inicio = linha.substring(7).trim();
                }
            }
            return pid < 0 ? Optional.empty()
                    : Optional.of(new ExecucaoAnterior(pid, inicio, processoExiste.test(pid)));
        } catch (IOException | RuntimeException exception) {
            log.debug("Marcador de execução ilegível em {}: {}", arquivo, LogSeguro.resumo(exception));
            return Optional.empty();
        }
    }

    public void registrar(long pid) {
        if (arquivo == null) {
            return;
        }
        try {
            Files.writeString(arquivo, "pid=" + pid + "\ninicio=" + OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS) + "\n",
                    StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException exception) {
            log.warn("Não foi possível gravar o marcador de execução em {}: {}", arquivo,
                    LogSeguro.resumo(exception));
        }
    }

    /** Apaga o marcador só se ele for desta execução: uma instância que falhou ao subir não apaga o de outra. */
    public void remover(long pid) {
        if (arquivo == null) {
            return;
        }
        try {
            if (lerAnterior().map(execucao -> execucao.pid() == pid).orElse(false)) {
                Files.deleteIfExists(arquivo);
            }
        } catch (IOException | RuntimeException exception) {
            log.warn("Não foi possível apagar o marcador de execução em {}: {}", arquivo,
                    LogSeguro.resumo(exception));
        }
    }

    /**
     * @param aindaExiste se o PID registrado continua existindo no Windows (pode ser outra instância da API ou, se o
     *                    número foi reaproveitado, outro programa)
     */
    public record ExecucaoAnterior(long pid, String inicio, boolean aindaExiste) {
    }
}
