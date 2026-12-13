import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { sessionCredentialsContext } from '../auth/session-credentials.context';
import { SessionExpiryService } from '../auth/session-expiry.service';
import type { AppError } from './app-error';
import { appErrorInterceptor } from './app-error.interceptor';

describe('appErrorInterceptor', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([appErrorInterceptor])), provideHttpClientTesting()]
    });
    http = TestBed.inject(HttpTestingController);
  });

  for (const [status, expected] of [
    [0, 'Não foi possível conectar ao servidor.'],
    [400, 'Confira os dados informados e tente novamente.'],
    [401, 'Usuário ou senha inválidos.'],
    [403, 'Você não tem permissão para realizar esta operação.'],
    [404, 'Produto não encontrado.'],
    [409, 'O registro informado já existe.'],
    [500, 'Ocorreu um erro inesperado.'],
    [503, 'Servidor ou banco de dados indisponível.']
  ] as const) {
    it(`mapeia status ${status}`, () => {
      TestBed.inject(HttpClient).get('/test').subscribe({
        error: (error: AppError) => expect(error.userMessage).toBe(expected)
      });
      http.expectOne('/test').flush(null, { status, statusText: 'Erro' });
    });
  }
});

describe('appErrorInterceptor com mensagens do servidor', () => {
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl'], { url: '/home' });
  let http: HttpTestingController;
  let message: string;

  const request = (status: number, body: object): void => {
    TestBed.inject(HttpClient).get('/api/teste').subscribe({
      error: (error: AppError) => message = error.userMessage
    });
    http.expectOne('/api/teste').flush(body, { status, statusText: 'Erro' });
  };

  beforeEach(() => {
    router.navigateByUrl.calls.reset();
    router.navigateByUrl.and.resolveTo(true);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([appErrorInterceptor])), provideHttpClientTesting(),
        { provide: Router, useValue: router }]
    });
    http = TestBed.inject(HttpTestingController);
  });

  it('leva para a tela de licença e mostra a mensagem do servidor quando a licença está bloqueada', () => {
    request(403, { code: 'LICENCA_INVALIDA', message: 'O período de teste terminou.' });
    expect(message).toBe('O período de teste terminou.');
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith('/licenca', { replaceUrl: true });
  });

  it('não navega de novo quando já está na tela de licença', () => {
    (Object.getOwnPropertyDescriptor(router, 'url')!.get as jasmine.Spy).and.returnValue('/licenca');
    request(403, { code: 'LICENCA_INVALIDA', message: 'Licença inválida.' });
    expect(router.navigateByUrl).not.toHaveBeenCalled();
    (Object.getOwnPropertyDescriptor(router, 'url')!.get as jasmine.Spy).and.returnValue('/home');
  });

  it('mostra a mensagem do servidor para recusa e indisponibilidade do servidor de licenças', () => {
    request(409, { code: 'LICENCA_RECUSADA', message: 'Este CNPJ já utilizou o período de teste.' });
    expect(message).toBe('Este CNPJ já utilizou o período de teste.');
    request(503, { code: 'SERVIDOR_LICENCA_INDISPONIVEL', message: 'Sem internet no servidor.' });
    expect(message).toBe('Sem internet no servidor.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('mostra a mensagem do servidor para dados inválidos', () => {
    request(400, { code: 'DADOS_INVALIDOS', message: 'Informe um CNPJ válido.' });
    expect(message).toBe('Informe um CNPJ válido.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('usa a mensagem genérica de dados inválidos quando o servidor não manda texto', () => {
    request(400, { code: 'DADOS_INVALIDOS', message: '  ' });
    expect(message).toBe('Confira os dados informados e tente novamente.');
    request(400, { code: 'OUTRO_CODIGO', message: 'Texto qualquer.' });
    expect(message).toBe('Confira os dados informados e tente novamente.');
  });

  it('mantém as mensagens genéricas para os demais códigos', () => {
    request(403, { code: 'ACESSO_NEGADO', message: 'Somente administradores.' });
    expect(message).toBe('Você não tem permissão para realizar esta operação.');
    request(409, { code: 'LICENCA_RECUSADA' });
    expect(message).toBe('O registro informado já existe.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });
});

describe('appErrorInterceptor com códigos e sessão', () => {
  const sessionExpiry = jasmine.createSpyObj<SessionExpiryService>('sessionExpiry', ['expire']);
  let http: HttpTestingController;
  let client: HttpClient;

  beforeEach(() => {
    sessionExpiry.expire.calls.reset();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([appErrorInterceptor])), provideHttpClientTesting(),
        { provide: SessionExpiryService, useValue: sessionExpiry }]
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
  });

  it('repassa o código e o corpo do erro, com a mensagem do servidor para produto ambíguo', () => {
    let error: AppError | undefined;
    client.get('/api/produtos/7702626213453').subscribe({ error: (e: AppError) => error = e });
    const body = { code: 'PRODUTO_AMBIGUO', message: 'Este código está ligado a mais de um produto.', produtos: [{ id: 1 }] };
    http.expectOne('/api/produtos/7702626213453').flush(body, { status: 409, statusText: 'Conflict' });

    expect(error?.status).toBe(409);
    expect(error?.code).toBe('PRODUTO_AMBIGUO');
    expect(error?.userMessage).toBe('Este código está ligado a mais de um produto.');
    expect(error?.details).toEqual(body);
  });

  it('orienta a conferir os dados quando o produto não é encontrado', () => {
    let error: AppError | undefined;
    client.get('/api/produtos/7702626213453').subscribe({ error: (e: AppError) => error = e });
    http.expectOne('/api/produtos/7702626213453').flush(
      { code: 'PRODUTO_NAO_ENCONTRADO', message: 'Produto não encontrado.' }, { status: 404, statusText: 'Not Found' });

    expect(error?.status).toBe(404);
    expect(error?.code).toBe('PRODUTO_NAO_ENCONTRADO');
    expect(error?.userMessage).toBe('Verifique os dados e tente novamente.');
  });

  it('mostra a mensagem do servidor para preço alterado e registro em uso', () => {
    const messages: string[] = [];
    client.patch('/api/produtos/15', {}).subscribe({ error: (e: AppError) => messages.push(e.userMessage) });
    http.expectOne('/api/produtos/15').flush({ code: 'PRECO_ALTERADO', message: 'O preço mudou.' },
      { status: 409, statusText: 'Conflict' });
    client.patch('/api/produtos/15', {}).subscribe({ error: (e: AppError) => messages.push(e.userMessage) });
    http.expectOne('/api/produtos/15').flush({ code: 'REGISTRO_EM_USO', message: 'Produto em uso.' },
      { status: 503, statusText: 'Unavailable' });

    expect(messages).toEqual(['O preço mudou.', 'Produto em uso.']);
  });

  it('encerra a sessão quando as credenciais da sessão deixam de valer', () => {
    let error: AppError | undefined;
    client.post('/api/produtos/15/entrada-estoque', {}, { context: sessionCredentialsContext() })
      .subscribe({ error: (e: AppError) => error = e });
    http.expectOne('/api/produtos/15/entrada-estoque')
      .flush({ code: 'CREDENCIAIS_INVALIDAS' }, { status: 401, statusText: 'Unauthorized' });

    expect(sessionExpiry.expire).toHaveBeenCalledTimes(1);
    expect(error?.status).toBe(401);
    expect(error?.userMessage).toContain('Entre novamente');
  });

  it('não encerra a sessão em 401 de credenciais digitadas (login, licença)', () => {
    client.post('/api/auth/login', {}).subscribe({ error: () => undefined });
    http.expectOne('/api/auth/login').flush({ code: 'CREDENCIAIS_INVALIDAS' }, { status: 401, statusText: 'Unauthorized' });

    expect(sessionExpiry.expire).not.toHaveBeenCalled();
  });
});
