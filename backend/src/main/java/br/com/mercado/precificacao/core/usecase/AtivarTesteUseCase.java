package br.com.mercado.precificacao.core.usecase;

import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.model.LicencaArmazenada;
import br.com.mercado.precificacao.core.model.SolicitacaoTeste;
import br.com.mercado.precificacao.core.model.StatusLicenca;
import br.com.mercado.precificacao.core.model.Usuario;
import br.com.mercado.precificacao.core.service.LicencaService;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.port.input.AtivarTesteInputPort;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;
import br.com.mercado.precificacao.port.output.ServidorLicencaOutputPort;

import java.time.Clock;
import java.time.Instant;

/**
 * Ativa o período de teste no servidor de licenças. Quem decide se o teste é concedido, e quando
 * ele começa e termina, é sempre o servidor de licenças: aqui só se confere e grava o token.
 */
public final class AtivarTesteUseCase implements AtivarTesteInputPort {
    private final AutenticarUsuarioInputPort autenticarUsuarioInputPort;
    private final UsuarioService usuarioService;
    private final LicencaService licencaService;
    private final IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort;
    private final ServidorLicencaOutputPort servidorLicencaOutputPort;
    private final ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort;
    private final Clock clock;

    public AtivarTesteUseCase(AutenticarUsuarioInputPort autenticarUsuarioInputPort,
                              UsuarioService usuarioService,
                              LicencaService licencaService,
                              IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort,
                              ServidorLicencaOutputPort servidorLicencaOutputPort,
                              ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort,
                              Clock clock) {
        this.autenticarUsuarioInputPort = autenticarUsuarioInputPort;
        this.usuarioService = usuarioService;
        this.licencaService = licencaService;
        this.identificacaoMaquinaOutputPort = identificacaoMaquinaOutputPort;
        this.servidorLicencaOutputPort = servidorLicencaOutputPort;
        this.armazenamentoLicencaOutputPort = armazenamentoLicencaOutputPort;
        this.clock = clock;
    }

    @Override
    public StatusLicenca executar(String usernameAdministrador, String senhaAdministrador,
                                  String cnpj, String email) {
        Usuario administrador = autenticarUsuarioInputPort.executar(usernameAdministrador, senhaAdministrador);
        if (!usuarioService.ehAdministrador(administrador)) {
            throw new AcessoNegadoException("Somente administradores podem ativar a licença.");
        }
        String cnpjValido = licencaService.validarCnpj(cnpj);
        String emailValido = licencaService.validarEmail(email);
        String fingerprint = licencaService.calcularFingerprint(identificacaoMaquinaOutputPort.identificar());

        String token = servidorLicencaOutputPort.ativarTeste(
                new SolicitacaoTeste(cnpjValido, emailValido, fingerprint));
        Instant maiorAnterior = armazenamentoLicencaOutputPort.ler()
                .map(LicencaArmazenada::maiorEmitidoEm).orElse(null);
        LicencaArmazenada nova = licencaService.aceitar(token, fingerprint, maiorAnterior);
        armazenamentoLicencaOutputPort.salvar(nova);
        return licencaService.avaliar(licencaService.decodificar(nova.token()), fingerprint,
                clock.instant(), nova.maiorEmitidoEm());
    }
}
