package br.com.mercado.precificacao.adapter.input.controller;

import br.com.mercado.precificacao.adapter.input.mapper.ProdutoInputMapper;
import br.com.mercado.precificacao.adapter.input.request.AtualizarPrecoRequest;
import br.com.mercado.precificacao.adapter.input.response.ProdutoResponse;
import br.com.mercado.precificacao.adapter.input.swagger.ProdutoControllerSwagger;
import br.com.mercado.precificacao.port.input.AtualizarPrecoProdutoInputPort;
import br.com.mercado.precificacao.port.input.BuscarProdutoPorCodigoInputPort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/produtos")
public class ProdutoController implements ProdutoControllerSwagger {
    private final BuscarProdutoPorCodigoInputPort buscarProdutoInputPort;
    private final AtualizarPrecoProdutoInputPort atualizarPrecoInputPort;
    private final ProdutoInputMapper produtoInputMapper;

    public ProdutoController(BuscarProdutoPorCodigoInputPort buscarProdutoInputPort,
                             AtualizarPrecoProdutoInputPort atualizarPrecoInputPort,
                             ProdutoInputMapper produtoInputMapper) {
        this.buscarProdutoInputPort = buscarProdutoInputPort;
        this.atualizarPrecoInputPort = atualizarPrecoInputPort;
        this.produtoInputMapper = produtoInputMapper;
    }

    @Override
    @GetMapping("/{ean}")
    public ProdutoResponse buscar(@PathVariable String ean,
                                  @RequestParam(required = false) Long produtoId) {
        return produtoInputMapper.toResponse(buscarProdutoInputPort.executar(ean, produtoId));
    }

    @Override
    @PatchMapping("/{id}")
    public ResponseEntity<Void> atualizar(
            @PathVariable Long id,
            @RequestBody AtualizarPrecoRequest request) {
        atualizarPrecoInputPort.executar(
                request.usuario().username(), request.usuario().password(), id, request.novoPreco(),
                request.precoAnterior());
        return ResponseEntity.noContent().build();
    }
}
