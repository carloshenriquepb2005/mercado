package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.model.Licenca;
import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.service.LicencaService;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;

import java.time.Clock;
import java.util.Optional;

public final class ConsultarStatusLicencaUseCase implements ConsultarStatusLicencaInputPort {
    private final ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort;
    private final IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort;
    private final LicencaService licencaService;
    private final Clock clock;

    public ConsultarStatusLicencaUseCase(ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort,
                                         IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort,
                                         LicencaService licencaService,
                                         Clock clock) {
        this.armazenamentoLicencaOutputPort = armazenamentoLicencaOutputPort;
        this.identificacaoMaquinaOutputPort = identificacaoMaquinaOutputPort;
        this.licencaService = licencaService;
        this.clock = clock;
    }

    @Override
    public StatusLicenca executar() {
        Optional<LicencaArmazenada> armazenada = armazenamentoLicencaOutputPort.ler();
        if (armazenada.isEmpty()) {
            return licencaService.naoAtivada();
        }
        Licenca licenca;
        try {
            licenca = licencaService.decodificar(armazenada.get().token());
        } catch (LicencaInvalidaException exception) {
            return licencaService.invalida();
        }
        String fingerprint = licencaService.calcularFingerprint(identificacaoMaquinaOutputPort.identificar());
        return licencaService.avaliar(licenca, fingerprint, clock.instant(), armazenada.get().maiorEmitidoEm());
    }
}
