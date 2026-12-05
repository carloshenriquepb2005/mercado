package br.com.mercado.precificacao.adapter.output.licenca;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Executa um comando do sistema e devolve a saída; falha se o comando terminar com erro. */
class ExecutorComando {
    private static final long TEMPO_MAXIMO_SEGUNDOS = 60;

    String executar(List<String> comando) {
        try {
            // As saídas usadas aqui são curtas (cabem no buffer do pipe): espera-se o fim antes de ler.
            Process processo = new ProcessBuilder(comando).redirectErrorStream(true).start();
            boolean terminou = processo.waitFor(TEMPO_MAXIMO_SEGUNDOS, TimeUnit.SECONDS);
            if (!terminou || processo.exitValue() != 0) {
                processo.destroyForcibly();
                throw new IllegalStateException("O comando de identificação da máquina falhou.");
            }
            return new String(processo.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Não foi possível executar o comando de identificação.", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Identificação da máquina interrompida.", exception);
        }
    }
}
