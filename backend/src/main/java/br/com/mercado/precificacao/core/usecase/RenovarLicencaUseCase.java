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

/**
 * Renova o "aluguel" da licença. Também é o sinal de vida que o painel do servidor de licenças
 * mostra, leva a contagem de logins por dia, e é por aqui que extensões, pagamentos, bloqueios e exclusões
 * feitos no painel chegam ao mercado.
 */
public final class RenovarLicencaUseCase implements RenovarLicencaInputPort {
    private final ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort;
    private final IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort;
    private final ServidorLicencaOutputPort servidorLicencaOutputPort;
    private final RegistroUsoOutputPort registroUsoOutputPort;
    private final LicencaService licencaService;
    private final Clock clock;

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
