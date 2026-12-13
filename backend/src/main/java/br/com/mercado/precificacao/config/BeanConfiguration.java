package br.com.mercado.precificacao.config;

import br.com.mercado.precificacao.adapter.input.mapper.EntradaEstoqueInputMapper;
import br.com.mercado.precificacao.adapter.input.mapper.LicencaInputMapper;
import br.com.mercado.precificacao.core.service.LicencaService;
import br.com.mercado.precificacao.core.usecase.AtivarTesteUseCase;
import br.com.mercado.precificacao.core.usecase.ConfirmarLicencaNoLoginUseCase;
import br.com.mercado.precificacao.core.usecase.ConsultarStatusLicencaUseCase;
import br.com.mercado.precificacao.core.usecase.ExigirLicencaAtivaUseCase;
import br.com.mercado.precificacao.core.usecase.RegistrarLoginUseCase;
import br.com.mercado.precificacao.core.usecase.RenovarLicencaUseCase;
import br.com.mercado.precificacao.port.input.RegistrarLoginInputPort;
import br.com.mercado.precificacao.port.output.RegistroUsoOutputPort;
import br.com.mercado.precificacao.port.input.AtivarTesteInputPort;
import br.com.mercado.precificacao.port.input.ConfirmarLicencaNoLoginInputPort;
import br.com.mercado.precificacao.port.input.ConsultarStatusLicencaInputPort;
import br.com.mercado.precificacao.port.input.ExigirLicencaAtivaInputPort;
import br.com.mercado.precificacao.port.input.RenovarLicencaInputPort;
import br.com.mercado.precificacao.port.output.ArmazenamentoLicencaOutputPort;
import br.com.mercado.precificacao.port.output.IdentificacaoMaquinaOutputPort;
import br.com.mercado.precificacao.port.output.ServidorLicencaOutputPort;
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
import br.com.mercado.precificacao.util.LogSeguro;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class BeanConfiguration {
    private static final Logger log = LoggerFactory.getLogger(BeanConfiguration.class);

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

    /**
     * Chave pública Ed25519 do servidor de licenças (DER/SPKI em base64). Fica no código, e não em
     * variável de ambiente, para que o cliente não possa trocá-la. A chave privada correspondente
     * existe somente como secret do Worker (seção 18 da especificação).
     */
    static final String CHAVE_PUBLICA_LICENCA = "MCowBQYDK2VwAyEAFxcbKMKMA7yI78/hYif10jUFSuZ8HHbRDKiOshC5mRc=";

    @Bean
    LicencaService licencaService() {
        return new LicencaService(CHAVE_PUBLICA_LICENCA);
    }

    @Bean
    LicencaInputMapper licencaInputMapper() {
        return new LicencaInputMapper();
    }

    @Bean
    ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort(
            ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort,
            IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort,
            LicencaService licencaService,
            Clock clock) {
        return new ConsultarStatusLicencaUseCase(armazenamentoLicencaOutputPort, identificacaoMaquinaOutputPort,
                licencaService, clock);
    }

    @Bean
    ExigirLicencaAtivaInputPort exigirLicencaAtivaInputPort(
            ConsultarStatusLicencaInputPort consultarStatusLicencaInputPort) {
        return new ExigirLicencaAtivaUseCase(consultarStatusLicencaInputPort);
    }

    @Bean
    AtivarTesteInputPort ativarTesteInputPort(
            AutenticarUsuarioInputPort autenticarUsuarioInputPort,
            UsuarioService usuarioService,
            LicencaService licencaService,
            IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort,
            ServidorLicencaOutputPort servidorLicencaOutputPort,
            ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort,
            Clock clock) {
        return new AtivarTesteUseCase(autenticarUsuarioInputPort, usuarioService, licencaService,
                identificacaoMaquinaOutputPort, servidorLicencaOutputPort, armazenamentoLicencaOutputPort, clock);
    }

    @Bean
    RenovarLicencaInputPort renovarLicencaInputPort(
            ArmazenamentoLicencaOutputPort armazenamentoLicencaOutputPort,
            IdentificacaoMaquinaOutputPort identificacaoMaquinaOutputPort,
            ServidorLicencaOutputPort servidorLicencaOutputPort,
            RegistroUsoOutputPort registroUsoOutputPort,
            LicencaService licencaService,
            Clock clock) {
        return new RenovarLicencaUseCase(armazenamentoLicencaOutputPort, identificacaoMaquinaOutputPort,
                servidorLicencaOutputPort, registroUsoOutputPort, licencaService, clock);
    }

    /**
     * Envia a contagem de logins ao servidor de licenças logo após o login. Uma única thread daemon com fila de um:
     * uma renovação pendente já leva a contagem de todos os logins que chegarem antes dela rodar, então os
     * pedidos a mais são descartados. Falha de rede ou do servidor vira aviso no log, nunca erro do login.
     */
    @Bean
    RegistrarLoginInputPort registrarLoginInputPort(RegistroUsoOutputPort registroUsoOutputPort, Clock clock,
                                                    RenovarLicencaInputPort renovarLicencaInputPort) {
        Executor executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(1),
                tarefa -> {
                    Thread thread = new Thread(tarefa, "envio-uso-licenca");
                    thread.setDaemon(true);
                    thread.setUncaughtExceptionHandler((origem, falha) -> log.warn(
                            "Não foi possível enviar a contagem de logins ao servidor de licenças agora; "
                                    + "segue guardada e vai na próxima renovação: {}", LogSeguro.resumo(falha)));
                    return thread;
                },
                new ThreadPoolExecutor.DiscardPolicy());
        return new RegistrarLoginUseCase(registroUsoOutputPort, clock, renovarLicencaInputPort, executor);
    }

    /**
     * O pool fica interno (não é bean): um bean Executor desligaria o executor padrão do Spring Boot.
     * Poucas threads daemon, que não seguram o desligamento da API.
     */
    @Bean
    ConfirmarLicencaNoLoginInputPort confirmarLicencaNoLoginInputPort(RenovarLicencaInputPort renovarLicencaInputPort) {
        ExecutorService executor = Executors.newFixedThreadPool(2, tarefa -> {
            Thread thread = new Thread(tarefa, "confirmacao-licenca");
            thread.setDaemon(true);
            return thread;
        });
        return new ConfirmarLicencaNoLoginUseCase(renovarLicencaInputPort, executor);
    }
}
