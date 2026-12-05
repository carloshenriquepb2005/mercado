package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Identifica a máquina pelo MachineGuid do Windows e pelos números de série da BIOS e da placa-mãe
 * (em outros sistemas, pelo /etc/machine-id). O valor é lido uma vez e mantido em memória; o hash é
 * calculado no core.
 */
@Component
public class IdentificacaoMaquinaAdapter implements IdentificacaoMaquinaOutputPort {
    static final List<String> COMANDO_WINDOWS = List.of("powershell.exe", "-NoProfile", "-NonInteractive",
            "-Command", "(Get-ItemProperty 'HKLM:\\SOFTWARE\\Microsoft\\Cryptography').MachineGuid;"
                    + "(Get-CimInstance Win32_BIOS).SerialNumber;"
                    + "(Get-CimInstance Win32_BaseBoard).SerialNumber");

    private final String sistemaOperacional;
    private final Path arquivoMachineId;
    private final ExecutorComando executorComando;
    private volatile String identificacao;

    public IdentificacaoMaquinaAdapter() {
        this(System.getProperty("os.name", ""), Path.of("/etc/machine-id"), new ExecutorComando());
    }

    IdentificacaoMaquinaAdapter(String sistemaOperacional, Path arquivoMachineId, ExecutorComando executorComando) {
        this.sistemaOperacional = sistemaOperacional;
        this.arquivoMachineId = arquivoMachineId;
        this.executorComando = executorComando;
    }

    @Override
    public String identificar() {
        String valor = identificacao;
        if (valor == null) {
            valor = ler();
            identificacao = valor;
        }
        return valor;
    }

    private String ler() {
        String bruto = sistemaOperacional.toLowerCase(Locale.ROOT).startsWith("windows")
                ? executorComando.executar(COMANDO_WINDOWS)
                : lerArquivo();
        String valor = bruto.lines().map(String::trim).filter(linha -> !linha.isEmpty())
                .collect(Collectors.joining("|"));
        if (valor.isEmpty()) {
            throw new IllegalStateException("Não foi possível identificar esta máquina.");
        }
        return valor;
    }

    private String lerArquivo() {
        try {
            return Files.readString(arquivoMachineId, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Não foi possível identificar esta máquina.", exception);
        }
    }
}
