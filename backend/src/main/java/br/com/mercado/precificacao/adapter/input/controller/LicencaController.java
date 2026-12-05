package br.com.mercado.precificacao.adapter.input.controller;

import br.com.mercado.precificacao.adapter.input.mapper.LicencaInputMapper;
import br.com.mercado.precificacao.adapter.input.request.AtivarTesteRequest;
import br.com.mercado.precificacao.adapter.input.response.LicencaStatusResponse;
import br.com.mercado.precificacao.adapter.input.swagger.LicencaControllerSwagger;
import br.com.mercado.precificacao.port.input.AtivarTesteInputPort;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/licenca")
public class LicencaController implements LicencaControllerSwagger {
    private final ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort;
    private final AtivarTesteInputPort ativarTesteInputPort;
    private final RenovarLicencaInputPort renovarLicencaInputPort;
    private final LicencaInputMapper licencaInputMapper;

    public LicencaController(ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort,
                             AtivarTesteInputPort ativarTesteInputPort,
                             RenovarLicencaInputPort renovarLicencaInputPort,
                             LicencaInputMapper licencaInputMapper) {
        this.consultarStatusLicencaInputPort = consultarStatusLicencaInputPort;
        this.ativarTesteInputPort = ativarTesteInputPort;
        this.renovarLicencaInputPort = renovarLicencaInputPort;
        this.licencaInputMapper = licencaInputMapper;
    }

    @Override
    @GetMapping("/status")
    public ResponseEntity<LicencaStatusResponse> consultarStatus() {
        return semCache(licencaInputMapper.toResponse(consultarStatusLicencaInputPort.executar()));
    }

    @Override
    @PostMapping("/ativar-teste")
    public ResponseEntity<LicencaStatusResponse> ativarTeste(@Valid @RequestBody AtivarTesteRequest request) {
        return semCache(licencaInputMapper.toResponse(ativarTesteInputPort.executar(
                request.administrador().username(), request.administrador().password(),
                request.cnpj(), request.email())));
    }

    @Override
    @PostMapping("/sincronizar")
    public ResponseEntity<LicencaStatusResponse> sincronizar() {
        renovarLicencaInputPort.executar(true);
        return consultarStatus();
    }

    private static ResponseEntity<LicencaStatusResponse> semCache(LicencaStatusResponse body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
