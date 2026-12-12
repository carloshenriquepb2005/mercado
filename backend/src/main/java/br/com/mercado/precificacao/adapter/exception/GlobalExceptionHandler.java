package br.com.mercado.precificacao.adapter.exception;

import br.com.mercado.precificacao.adapter.input.mapper.ProdutoInputMapper;
import br.com.mercado.precificacao.adapter.input.response.ApiErrorResponse;
import br.com.mercado.precificacao.adapter.input.response.ProdutoAmbiguoResponse;
import br.com.mercado.precificacao.core.exception.AcessoNegadoException;
import br.com.mercado.precificacao.core.exception.CodigoBarrasInvalidoException;
import br.com.mercado.precificacao.core.exception.CredenciaisInvalidasException;
import br.com.mercado.precificacao.core.exception.DadosLicencaInvalidosException;
import br.com.mercado.precificacao.core.exception.LicencaInvalidaException;
import br.com.mercado.precificacao.core.exception.LicencaRecusadaException;
import br.com.mercado.precificacao.core.exception.PrecoAlteradoException;
import br.com.mercado.precificacao.core.exception.PrecoInvalidoException;
import br.com.mercado.precificacao.core.exception.ProdutoAmbiguoException;
import br.com.mercado.precificacao.core.exception.EstoqueLimiteExcedidoException;
import br.com.mercado.precificacao.core.exception.ProdutoNaoEncontradoException;
import br.com.mercado.precificacao.core.exception.QuantidadeInvalidaException;
import br.com.mercado.precificacao.core.exception.DataVencimentoInvalidaException;
import br.com.mercado.precificacao.core.exception.SenhaCaixaInvalidaException;
import br.com.mercado.precificacao.core.exception.ServidorLicencaIndisponivelException;
import br.com.mercado.precificacao.core.exception.ServidorNaoValidadoException;
import br.com.mercado.precificacao.core.exception.UsuarioInvalidoException;
import br.com.mercado.precificacao.core.exception.UsuarioJaExisteException;
import br.com.mercado.precificacao.core.exception.UsuarioNaoEncontradoException;
import br.com.mercado.precificacao.util.ContextoLog;
import br.com.mercado.precificacao.util.LogSeguro;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final String DADOS_INVALIDOS = "Os dados informados são inválidos.";
    private static final ProdutoInputMapper PRODUTO_MAPPER = new ProdutoInputMapper();

    @ExceptionHandler(CredenciaisInvalidasException.class)
    ResponseEntity<ApiErrorResponse> handleUnauthorized(CredenciaisInvalidasException exception,
                                                        HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, "CREDENCIAIS_INVALIDAS", exception.getMessage(), request);
    }

    @ExceptionHandler(SenhaCaixaInvalidaException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidCashierPassword(SenhaCaixaInvalidaException exception,
                                                                  HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, "SENHA_CAIXA_INVALIDA", exception.getMessage(), request);
    }

    @ExceptionHandler(ServidorNaoValidadoException.class)
    ResponseEntity<ApiErrorResponse> handleServerNotValidated(ServidorNaoValidadoException exception,
                                                               HttpServletRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "CONEXAO_NAO_VALIDADA", exception.getMessage(), request);
    }

    @ExceptionHandler(AcessoNegadoException.class)
    ResponseEntity<ApiErrorResponse> handleForbidden(AcessoNegadoException exception,
                                                     HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, "ACESSO_NEGADO", exception.getMessage(), request);
    }

    @ExceptionHandler(LicencaInvalidaException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidLicense(LicencaInvalidaException exception,
                                                          HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, "LICENCA_INVALIDA", exception.getMessage(), request);
    }

    @ExceptionHandler(LicencaRecusadaException.class)
    ResponseEntity<ApiErrorResponse> handleRefusedLicense(LicencaRecusadaException exception,
                                                          HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "LICENCA_RECUSADA", exception.getMessage(), request);
    }

    @ExceptionHandler(ServidorLicencaIndisponivelException.class)
    ResponseEntity<ApiErrorResponse> handleLicenseServerUnavailable(ServidorLicencaIndisponivelException exception,
                                                                    HttpServletRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "SERVIDOR_LICENCA_INDISPONIVEL", exception.getMessage(),
                request);
    }

    @ExceptionHandler(UsuarioJaExisteException.class)
    ResponseEntity<ApiErrorResponse> handleUserAlreadyExists(UsuarioJaExisteException exception,
                                                             HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "USUARIO_JA_EXISTE", exception.getMessage(), request);
    }

    @ExceptionHandler(UsuarioNaoEncontradoException.class)
    ResponseEntity<ApiErrorResponse> handleUserNotFound(UsuarioNaoEncontradoException exception,
                                                        HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "USUARIO_NAO_ENCONTRADO", exception.getMessage(), request);
    }

    @ExceptionHandler(ProdutoNaoEncontradoException.class)
    ResponseEntity<ApiErrorResponse> handleNotFound(ProdutoNaoEncontradoException exception,
                                                    HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "PRODUTO_NAO_ENCONTRADO", exception.getMessage(), request);
    }

    @ExceptionHandler(ProdutoAmbiguoException.class)
    ResponseEntity<ProdutoAmbiguoResponse> handleAmbiguousProduct(ProdutoAmbiguoException exception,
                                                                  HttpServletRequest request) {
        HttpStatus status = HttpStatus.CONFLICT;
        ProdutoAmbiguoResponse body = new ProdutoAmbiguoResponse(
                OffsetDateTime.now(ZONE), status.value(), status.getReasonPhrase(), "PRODUTO_AMBIGUO",
                exception.getMessage(), request.getRequestURI(),
                exception.getCandidatos().stream().map(PRODUTO_MAPPER::toResponse).toList());
        return ResponseEntity.status(status).body(body);
    }

    @ExceptionHandler(PrecoAlteradoException.class)
    ResponseEntity<ApiErrorResponse> handlePriceChanged(PrecoAlteradoException exception,
                                                        HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "PRECO_ALTERADO", exception.getMessage(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiErrorResponse> handleNoResource(NoResourceFoundException exception,
                                                      HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "RECURSO_NAO_ENCONTRADO", "Recurso não encontrado.", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException exception,
                                                              HttpServletRequest request) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "METODO_NAO_SUPORTADO",
                "Operação não suportada neste endereço.", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException exception,
                                                                 HttpServletRequest request) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "TIPO_NAO_SUPORTADO",
                "O corpo da requisição deve ser JSON.", request);
    }

    @ExceptionHandler({PrecoInvalidoException.class, QuantidadeInvalidaException.class,
            DataVencimentoInvalidaException.class, EstoqueLimiteExcedidoException.class, CodigoBarrasInvalidoException.class,
            UsuarioInvalidoException.class, DadosLicencaInvalidosException.class,
            IllegalArgumentException.class, ConstraintViolationException.class,
            MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<ApiErrorResponse> handleBadRequest(Exception exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "DADOS_INVALIDOS", mensagemDadosInvalidos(exception), request);
    }

    /** O app exibe esta mensagem ao usuário: nunca devolve o texto técnico do framework. */
    private static String mensagemDadosInvalidos(Exception exception) {
        if (exception instanceof HttpMessageNotReadableException) {
            return "O corpo da requisição é inválido.";
        }
        if (exception instanceof MethodArgumentTypeMismatchException
                || exception instanceof MissingServletRequestParameterException) {
            return DADOS_INVALIDOS;
        }
        if (exception instanceof ConstraintViolationException violacao) {
            // getMessage() traz o caminho do parâmetro ("atualizar.id: ..."); usa só a mensagem da restrição.
            return violacao.getConstraintViolations().stream()
                    .map(ConstraintViolation::getMessage)
                    .sorted()
                    .findFirst()
                    .orElse(DADOS_INVALIDOS);
        }
        return exception.getMessage();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception,
                                                      HttpServletRequest request) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fieldError -> fieldError.getDefaultMessage())
                .orElse(DADOS_INVALIDOS);
        return error(HttpStatus.BAD_REQUEST, "DADOS_INVALIDOS", message, request);
    }

    /**
     * A linha do produto está bloqueada por outra transação (por exemplo, no sistema principal) além do
     * innodb_lock_wait_timeout da sessão: nada foi gravado.
     */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<ApiErrorResponse> handleLocked(PessimisticLockingFailureException exception,
                                                  HttpServletRequest request) {
        log.warn("Registro bloqueado por outra transação em {} {}: {} {}", request.getMethod(),
                request.getRequestURI(), exception.getClass().getSimpleName(), LogSeguro.detalhesBanco(exception));
        return error(HttpStatus.SERVICE_UNAVAILABLE, "REGISTRO_EM_USO",
                "Este produto está sendo alterado em outro terminal. Tente novamente em instantes.", request);
    }

    /** Sem conexão disponível (banco fora do ar ou pool esgotado) a transação nem começa. */
    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<ApiErrorResponse> handleDatabase(Exception exception, HttpServletRequest request) {
        // Sem getMessage(): a mensagem do driver pode trazer valores (ex.: "Duplicate entry 'x' for key").
        log.warn("Falha de acesso ao banco legado em {} {}: {} {}", request.getMethod(), request.getRequestURI(),
                exception.getClass().getSimpleName(), LogSeguro.detalhesBanco(exception));
        return error(HttpStatus.SERVICE_UNAVAILABLE, "BANCO_INDISPONIVEL",
                "Servidor ou banco de dados indisponível.", request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception, HttpServletRequest request) {
        // O stack trace é mantido, mas sem as mensagens (podem conter dados digitados ou lidos do banco).
        log.error("Erro inesperado ao processar {} {}", request.getMethod(), request.getRequestURI(),
                LogSeguro.semMensagens(exception));
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO",
                "Ocorreu um erro inesperado.", request);
    }

    private static ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message,
                                                           HttpServletRequest request) {
        // O filtro de acesso lê este atributo para escrever o código do erro na linha da requisição.
        request.setAttribute(ContextoLog.CODIGO_ERRO, code);
        ApiErrorResponse body = new ApiErrorResponse(
                OffsetDateTime.now(ZONE), status.value(), status.getReasonPhrase(), code,
                message == null || message.isBlank() ? DADOS_INVALIDOS : message,
                request.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }
}
