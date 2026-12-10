package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.service.LicencaService;
import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;
import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;
import br.com.mercado.precificacao.port.output.ServidorLicencaOutputPort;

import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Renova o "aluguel" da licença. Também é o sinal de vida que o painel do servidor de licenças
 * mostra, leva a contagem de logins por dia, e é por aqui que extensões, pagamentos, bloqueios e exclusões
 * feitos no painel chegam ao mercado.
 *
 * <p>Cada login força uma renovação. Com vários logins ao mesmo tempo, só uma renovação forçada vai ao servidor
 * de licenças; as outras esperam e recebem o resultado dela, em vez de disputar o servidor e o arquivo.
 */
public final class RenovarLicencaUseCase implements RenovarLicencaInputPort {
    private final ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort;
    private final IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort;
    private final ServidorLicencaOutputPort servidorLicencaOutputPort;
    private final RegistroUsoOutputPort registroUsoOutputPort;
    private final LicencaService licencaService;
    private final Clock clock;
    private final Object travaRenovacaoForcada = new Object();
    private CompletableFuture<Boolean> renovacaoForcadaEmAndamento;

    public RenovarLicencaUseCase(ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort,
                                 IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort,
                                 ServidorLicencaOutputPort servidorLicencaOutputPort,
                                 RegistroUsoOutputPort registroUsoOutputPort,
                                 LicencaService licencaService,
                                 Clock clock) {
        this.armazenamentoLicencaOutputPort = armazenamentoLicencaOutputPort;
        this.identificacaoMaquinaOutputPort = identificacaoMaquinaOutputPort;
        this.servidorLicencaOutputPort = servidorLicencaOutputPort;
        this.registroUsoOutputPort = registroUsoOutputPort;
        this.licencaService = licencaService;
        this.clock = clock;
    }

    @Override
    public boolean executar(boolean forcar) {
        return forcar ? renovarForcadaUmaVez() : renovar(false);
    }

    private boolean renovarForcadaUmaVez() {
        CompletableFuture<Boolean> emAndamento;
        boolean executaAqui = false;
        synchronized (travaRenovacaoForcada) {
            if (renovacaoForcadaEmAndamento == null) {
                renovacaoForcadaEmAndamento = new CompletableFuture<>();
                executaAqui = true;
            }
            emAndamento = renovacaoForcadaEmAndamento;
        }
        if (!executaAqui) {
            return aguardar(emAndamento);
        }
        try {
            boolean renovada = renovar(true);
            emAndamento.complete(renovada);
            return renovada;
        } catch (RuntimeException | Error falha) {
            emAndamento.completeExceptionally(falha);
            throw falha;
        } finally {
            synchronized (travaRenovacaoForcada) {
                renovacaoForcadaEmAndamento = null;
            }
        }
    }

    private static boolean aguardar(CompletableFuture<Boolean> emAndamento) {
        try {
            return emAndamento.join();
        } catch (CompletionException falha) {
            if (falha.getCause() instanceof RuntimeException causa) {
                throw causa;
            }
            throw falha;
        }
    }

    private boolean renovar(boolean forcar) {
        Optional<LicencaArmazenada> armazenada = armazenamentoLicencaOutputPort.ler();
        if (armazenada.isEmpty()) {
            return false;
        }
        if (!forcar && !licencaService.deveRenovar(armazenada.get().token(), clock.instant())) {
            return false;
        }
        String fingerprint = licencaService.calcularFingerprint(identificacaoMaquinaOutputPort.identificar());
        String token = servidorLicencaOutputPort.renovar(fingerprint, registroUsoOutputPort.loginsPorDia());
        armazenamentoLicencaOutputPort.salvar(
                licencaService.aceitar(token, fingerprint, armazenada.get().maiorEmitidoEm()));
        return true;
    }
}
