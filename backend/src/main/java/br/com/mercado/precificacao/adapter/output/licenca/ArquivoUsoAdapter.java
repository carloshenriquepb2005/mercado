package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;
import br.com.mercado.precificacao.util.LogSeguro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Guarda os logins por dia em {@code uso.dat}, ao lado do arquivo de licença e fora do banco legado:
 * uma linha {@code AAAA-MM-DD=total} por dia.
 */
@Component
public class ArquivoUsoAdapter implements RegistroUsoOutputPort {
    private static final Logger log = LoggerFactory.getLogger(ArquivoUsoAdapter.class);
    private static final String NOME_ARQUIVO = "uso.dat";
    private static final int DIAS_GUARDADOS = 31;
    private final Path arquivo;

    public ArquivoUsoAdapter(@Value("${app.licenca.arquivo}") Path arquivoLicenca) {
        this.arquivo = arquivoLicenca.toAbsolutePath().resolveSibling(NOME_ARQUIVO);
    }

    @Override
    public synchronized void registrarLogin(LocalDate dia) {
        try {
            TreeMap<LocalDate, Integer> logins = ler();
            logins.merge(dia, 1, Integer::sum);
            logins.headMap(dia.minusDays(DIAS_GUARDADOS - 1L)).clear();
            gravar(logins);
        } catch (IOException | RuntimeException exception) {
            log.warn("Não foi possível registrar o login para a estatística de uso em {}: {}", arquivo,
                    LogSeguro.resumo(exception));
        }
    }

    @Override
    public synchronized Map<LocalDate, Integer> loginsPorDia() {
        try {
            return ler();
        } catch (IOException | RuntimeException exception) {
            log.warn("Arquivo de uso ilegível em {}: {}", arquivo, LogSeguro.resumo(exception));
            return Map.of();
        }
    }

    /** Linhas inválidas são ignoradas: perder uma contagem é melhor que parar de contar. */
    private TreeMap<LocalDate, Integer> ler() throws IOException {
        TreeMap<LocalDate, Integer> logins = new TreeMap<>();
        if (!Files.isRegularFile(arquivo)) {
            return logins;
        }
        for (String linha : Files.readAllLines(arquivo, StandardCharsets.UTF_8)) {
            String[] partes = linha.trim().split("=", 2);
            try {
                int total = Integer.parseInt(partes.length == 2 ? partes[1] : "");
                if (total > 0) {
                    logins.put(LocalDate.parse(partes[0]), total);
                }
            } catch (NumberFormatException | DateTimeParseException exception) {
                log.debug("Linha ignorada no arquivo de uso.");
            }
        }
        return logins;
    }

    private void gravar(Map<LocalDate, Integer> logins) throws IOException {
        Files.createDirectories(arquivo.getParent());
        Path temporario = arquivo.resolveSibling(arquivo.getFileName() + ".tmp");
        String conteudo = logins.entrySet().stream()
                .map(entrada -> entrada.getKey() + "=" + entrada.getValue() + "\n")
                .collect(Collectors.joining());
        Files.writeString(temporario, conteudo, StandardCharsets.UTF_8);
        Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
