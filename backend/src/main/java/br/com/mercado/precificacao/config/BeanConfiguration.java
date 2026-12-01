package br.com.mercado.precificacao.config;

import br.com.mercado.precificacao.adapter.input.mapper.EntradaEstoqueInputMapper;
import br.com.mercado.precificacao.adapter.input.mapper.LogAlteracaoInputMapper;
import br.com.mercado.precificacao.adapter.input.mapper.ProdutoInputMapper;
import br.com.mercado.precificacao.adapter.input.mapper.UsuarioInputMapper;
import br.com.mercado.precificacao.adapter.output.persistence.mapper.ProdutoPersistenceMapper;
import br.com.mercado.precificacao.core.service.LogAlteracaoService;
import br.com.mercado.precificacao.core.service.ProdutoService;
import br.com.mercado.precificacao.core.service.UsuarioService;
import br.com.mercado.precificacao.core.usecase.AtualizarPrecoProdutoUseCase;
import br.com.mercado.precificacao.core.usecase.AutenticarUsuarioUseCase;
import br.com.mercado.precificacao.core.usecase.BuscarProdutoPorCodigoUseCase;
import br.com.mercado.precificacao.core.usecase.CadastrarUsuarioUseCase;
import br.com.mercado.precificacao.core.usecase.ConsultarHistoricoPessoalUseCase;
import br.com.mercado.precificacao.core.usecase.ConsultarLogsAlteracaoUseCase;
import br.com.mercado.precificacao.core.usecase.EditarUsuarioUseCase;
import br.com.mercado.precificacao.core.usecase.ListarPerfisAcessoUseCase;
import br.com.mercado.precificacao.core.usecase.ListarUsuariosUseCase;
import br.com.mercado.precificacao.core.usecase.RegistrarEntradaEstoqueUseCase;
import br.com.mercado.precificacao.core.usecase.TestarConexaoServidorUseCase;
import br.com.mercado.precificacao.core.usecase.ValidarSenhaCaixaUseCase;
import br.com.mercado.precificacao.port.input.AtualizarPrecoProdutoInputPort;
import br.com.mercado.precificacao.port.input.AutenticarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.BuscarProdutoPorCodigoInputPort;
import br.com.mercado.precificacao.port.input.CadastrarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ConsultarHistoricoPessoalInputPort;
import br.com.mercado.precificacao.port.input.ConsultarLogsAlteracaoInputPort;
import br.com.mercado.precificacao.port.input.EditarUsuarioInputPort;
import br.com.mercado.precificacao.port.input.ListarPerfisAcessoInputPort;
import br.com.mercado.precificacao.port.input.ListarUsuariosInputPort;
import br.com.mercado.precificacao.port.input.RegistrarEntradaEstoqueInputPort;
import br.com.mercado.precificacao.port.input.TestarConexaoServidorInputPort;
import br.com.mercado.precificacao.port.input.ValidarSenhaCaixaInputPort;
import br.com.mercado.precificacao.port.output.AtualizarPrecoProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoOutputPort;
import br.com.mercado.precificacao.port.output.BuscarProdutoSimilarOutputPort;
import br.com.mercado.precificacao.port.output.BuscarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.CadastrarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.ConsultarLogsAlteracaoOutputPort;
import br.com.mercado.precificacao.port.output.EditarUsuarioOutputPort;
import br.com.mercado.precificacao.port.output.ExecutarEmTransacaoOutputPort;
import br.com.mercado.precificacao.port.output.ListarPerfisAcessoOutputPort;
import br.com.mercado.precificacao.port.output.ListarUsuariosOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarEntradaEstoqueOutputPort;
import br.com.mercado.precificacao.port.output.RegistrarLogAlteracaoOutputPort;
import br.com.mercado.precificacao.port.output.ValidarSenhaCaixaOutputPort;
import br.com.mercado.precificacao.port.output.VerificarUsuarioReferenciaOutputPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class BeanConfiguration {
    @Bean
    AutenticarUsuarioInputPort autenticarUsuarioInputPort(BuscarUsuarioOutputPort buscarUsuarioOutputPort) {
        return new AutenticarUsuarioUseCase(buscarUsuarioOutputPort);
    }

    @Bean
    BuscarProdutoPorCodigoInputPort buscarProdutoPorCodigoInputPort(
            BuscarProdutoOutputPort buscarProdutoOutputPort,
            BuscarProdutoSimilarOutputPort buscarProdutoSimilarOutputPort) {
        return new BuscarProdutoPorCodigoUseCase(buscarProdutoOutputPort, buscarProdutoSimilarOutputPort);
    }

    @Bean
    AtualizarPrecoProdutoInputPort atualizarPrecoProdutoInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            BuscarProdutoOutputPort buscarProdutoOutputPort,
            AtualizarPrecoProdutoOutputPort atualizarPrecoProdutoOutputPort,
            RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort,
            ExecutarEmTransacaoOutputPort transacaoOutputPort,
            ProdutoService produtoService,
            LogAlteracaoService logAlteracaoService,
            Clock clock) {
        return new AtualizarPrecoProdutoUseCase(autenticarUsuarioInputPort, buscarProdutoOutputPort,
                atualizarPrecoProdutoOutputPort, registrarLogAlteracaoOutputPort, transacaoOutputPort,
                produtoService, logAlteracaoService, clock);
    }

    @Bean
    RegistrarEntradaEstoqueInputPort registrarEntradaEstoqueInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            BuscarProdutoOutputPort buscarProdutoOutputPort,
            RegistrarEntradaEstoqueOutputPort registrarEntradaEstoqueOutputPort,
            RegistrarLogAlteracaoOutputPort registrarLogAlteracaoOutputPort,
            ExecutarEmTransacaoOutputPort transacaoOutputPort,
            ProdutoService produtoService,
            LogAlteracaoService logAlteracaoService,
            Clock clock) {
        return new RegistrarEntradaEstoqueUseCase(autenticarUsuarioInputPort, buscarProdutoOutputPort,
                registrarEntradaEstoqueOutputPort, registrarLogAlteracaoOutputPort, transacaoOutputPort,
                produtoService, logAlteracaoService, clock);
    }

    @Bean
    ConsultarLogsAlteracaoInputPort consultarLogsAlteracaoInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            ConsultarLogsAlteracaoOutputPort consultarLogsAlteracaoOutputPort,
            UsuarioService usuarioService,
            LogAlteracaoService logAlteracaoService) {
        return new ConsultarLogsAlteracaoUseCase(autenticarUsuarioInputPort, consultarLogsAlteracaoOutputPort,
                usuarioService, logAlteracaoService);
    }

    @Bean
    ConsultarHistoricoPessoalInputPort consultarHistoricoPessoalInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            ConsultarLogsAlteracaoOutputPort consultarLogsAlteracaoOutputPort,
            LogAlteracaoService logAlteracaoService) {
        return new ConsultarHistoricoPessoalUseCase(autenticarUsuarioInputPort, consultarLogsAlteracaoOutputPort,
                logAlteracaoService);
    }

    @Bean
    LogAlteracaoService logAlteracaoService() {
        return new LogAlteracaoService();
    }

    @Bean
    LogAlteracaoInputMapper logAlteracaoInputMapper() {
        return new LogAlteracaoInputMapper();
    }

    @Bean
    CadastrarUsuarioInputPort cadastrarUsuarioInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort,
            CadastrarUsuarioOutputPort cadastrarUsuarioOutputPort,
            UsuarioService usuarioService) {
        return new CadastrarUsuarioUseCase(autenticarUsuarioInputPort, listarPerfisAcessoOutputPort,
                cadastrarUsuarioOutputPort, usuarioService);
    }

    @Bean
    ListarUsuariosInputPort listarUsuariosInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            ListarUsuariosOutputPort listarUsuariosOutputPort,
            UsuarioService usuarioService) {
        return new ListarUsuariosUseCase(autenticarUsuarioInputPort, listarUsuariosOutputPort, usuarioService);
    }

    @Bean
    EditarUsuarioInputPort editarUsuarioInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort,
            EditarUsuarioOutputPort editarUsuarioOutputPort,
            UsuarioService usuarioService) {
        return new EditarUsuarioUseCase(autenticarUsuarioInputPort, listarPerfisAcessoOutputPort,
                editarUsuarioOutputPort, usuarioService);
    }

    @Bean
    ListarPerfisAcessoInputPort listarPerfisAcessoInputPort(
            ListarPerfisAcessoOutputPort listarPerfisAcessoOutputPort) {
        return new ListarPerfisAcessoUseCase(listarPerfisAcessoOutputPort);
    }

    @Bean
    UsuarioService usuarioService() {
        return new UsuarioService();
    }

    @Bean
    UsuarioInputMapper usuarioInputMapper() {
        return new UsuarioInputMapper();
    }

    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }

    @Bean
    EntradaEstoqueInputMapper entradaEstoqueInputMapper() {
        return new EntradaEstoqueInputMapper();
    }

    @Bean
    ProdutoService produtoService() {
        return new ProdutoService();
    }

    @Bean
    ProdutoPersistenceMapper produtoPersistenceMapper() {
        return new ProdutoPersistenceMapper();
    }

    @Bean
    ProdutoInputMapper produtoInputMapper() {
        return new ProdutoInputMapper();
    }

    @Bean
    TestarConexaoServidorInputPort testarConexaoServidorInputPort(
            VerificarUsuarioReferenciaOutputPort verificarUsuarioReferenciaOutputPort) {
        return new TestarConexaoServidorUseCase(verificarUsuarioReferenciaOutputPort);
    }

    @Bean
    ValidarSenhaCaixaInputPort validarSenhaCaixaInputPort(
            ValidarSenhaCaixaOutputPort validarSenhaCaixaOutputPort) {
        return new ValidarSenhaCaixaUseCase(validarSenhaCaixaOutputPort);
    }
}
