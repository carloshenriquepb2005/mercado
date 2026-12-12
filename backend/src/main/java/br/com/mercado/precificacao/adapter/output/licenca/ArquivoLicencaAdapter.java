package br.com.mercado.precificacao.adapter.output.licenca;

import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.util.LogSeguro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Guarda o token assinado fora do banco legado (por padrão em C:\ProgramData\PrecificacaoAPI).
 * Editar o arquivo invalida a assinatura; apagá-lo só obriga a ativar de novo, e o servidor de
 * licenças devolve o mesmo período de teste.
 */
@Component
public class ArquivoLicencaAdapter implements ArmazenamentoLicencaOutputPort {
    private static final Logger log = LoggerFactory.getLogger(ArquivoLicencaAdapter.class);
    private final Path arquivo;

    public ArquivoLicencaAdapter(@Value("${app.licenca.arquivo}") Path arquivo) {
        this.arquivo = arquivo.toAbsolutePath();
    }

    @Override
    public Optional<LicencaArmazenada> ler() {
        if (!Files.isRegularFile(arquivo)) {
            return Optional.empty();
        }
        try {
            List<String> linhas = Files.readAllLines(arquivo, StandardCharsets.UTF_8);
            if (linhas.size() < 2 || linhas.get(0).isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new LicencaArmazenada(linhas.get(0).trim(),
                    Instant.ofEpochSecond(Long.parseLong(linhas.get(1).trim()))));
        } catch (IOException | RuntimeException exception) {
            log.warn("Arquivo de licença ilegível em {}: {}", arquivo, LogSeguro.resumo(exception));
            return Optional.empty();
        }
    }

    /**
     * Grava em um temporário próprio e troca o arquivo de uma vez: quem lê nunca vê o arquivo pela metade.
     * As gravações são serializadas e cada uma usa o seu temporário, para que duas renovações simultâneas
     * não disputem o mesmo arquivo.
     */
    @Override
    public synchronized void salvar(LicencaArmazenada licenca) {
        Path temporario = null;
        try {
            Files.createDirectories(arquivo.getParent());
            temporario = Files.createTempFile(arquivo.getParent(), arquivo.getFileName() + ".", ".tmp");
            Files.writeString(temporario,
                    licenca.token() + "\n" + licenca.maiorEmitidoEm().getEpochSecond() + "\n",
                    StandardCharsets.UTF_8);
            Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            apagarSemFalhar(temporario);
            throw new UncheckedIOException("Não foi possível gravar o arquivo de licença.", exception);
        }
    }

    /** Visível ao pacote só para o teste exercitar a falha de exclusão, que no disco real não dá para forçar. */
    static void apagarSemFalhar(Path temporario) {
        if (temporario == null) {
            return;
        }
        try {
            Files.deleteIfExists(temporario);
        } catch (IOException exception) {
            log.debug("Temporário da licença não apagado.");
        }
    }
}
