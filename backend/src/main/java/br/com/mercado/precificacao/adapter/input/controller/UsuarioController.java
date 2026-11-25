package br.com.mercado.precificacao.adapter.input.controller;

import br.com.mercado.precificacao.adapter.input.mapper.UsuarioInputMapper;
import br.com.mercado.precificacao.adapter.input.request.CadastrarUsuarioRequest;
import br.com.mercado.precificacao.adapter.input.response.PerfilAcessoResponse;
import br.com.mercado.precificacao.adapter.input.response.UsuarioCadastradoResponse;
import br.com.mercado.precificacao.adapter.input.swagger.UsuarioControllerSwagger;
import br.com.mercado.precificacao.port.input.CadastrarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ListarPerfisAcessoInputPort;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController implements UsuarioControllerSwagger {
    private final CadastrarUsuarioInputPort cadastrarUsuarioInputPort;
    private final ListarPerfisAcessoInputPort listarPerfisAcessoInputPort;
    private final UsuarioInputMapper usuarioInputMapper;

    public UsuarioController(CadastrarUsuarioInputPort cadastrarUsuarioInputPort,
                             ListarPerfisAcessoInputPort listarPerfisAcessoInputPort,
                             UsuarioInputMapper usuarioInputMapper) {
        this.cadastrarUsuarioInputPort = cadastrarUsuarioInputPort;
        this.listarPerfisAcessoInputPort = listarPerfisAcessoInputPort;
        this.usuarioInputMapper = usuarioInputMapper;
    }

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioCadastradoResponse cadastrar(@Valid @RequestBody CadastrarUsuarioRequest request) {
        return usuarioInputMapper.toResponse(cadastrarUsuarioInputPort.executar(
                request.administrador().username(), request.administrador().password(),
                request.nome(), request.senha(), request.perfil()));
    }

    @Override
    @GetMapping("/perfis-acesso")
    public List<PerfilAcessoResponse> listarPerfisAcesso() {
        return listarPerfisAcessoInputPort.executar().stream().map(usuarioInputMapper::toResponse).toList();
    }
}
