import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ApiConfigService } from '../../../core/config/api-config.service';
import { ChangeLogApiService } from './change-log-api.service';

describe('ChangeLogApiService', () => {
  let service: ChangeLogApiService;
  let http: HttpTestingController;
  const config = jasmine.createSpyObj<ApiConfigService>('config', ['baseUrl']);
  const administrador = { username: 'Admin', password: 'segredo' };
  const page = { itens: [], pagina: 0, tamanho: 20, totalElementos: 0, totalPaginas: 0 };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ApiConfigService, useValue: config }]
    });
    config.baseUrl.and.returnValue('http://servidor:8080');
    service = TestBed.inject(ChangeLogApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta com as credenciais do administrador no corpo, nunca na URL', () => {
    service.consultar(administrador, { pagina: 0, tamanho: 20 }).subscribe((result) => expect(result).toEqual(page));
    const request = http.expectOne('http://servidor:8080/api/logs-alteracoes/consulta');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ administrador, pagina: 0, tamanho: 20 });
    expect(request.request.urlWithParams).not.toContain('segredo');
    expect(request.request.headers.keys().length).toBe(0);
    request.flush(page);
  });

  it('envia somente os filtros preenchidos, sem espaços nas pontas', () => {
    service.consultar(administrador, {
      busca: ' maria ',
      acao: 'ALTERACAO_PRECO_APP',
      dataInicial: '2026-11-01',
      horaInicial: '08:00',
      dataFinal: '2026-11-30',
      horaFinal: '18:30',
      pagina: 2,
      tamanho: 20
    }).subscribe();
    const request = http.expectOne('http://servidor:8080/api/logs-alteracoes/consulta');
    expect(request.request.body).toEqual({
      administrador,
      busca: 'maria',
      acao: 'ALTERACAO_PRECO_APP',
      dataInicial: '2026-11-01',
      horaInicial: '08:00',
      dataFinal: '2026-11-30',
      horaFinal: '18:30',
      pagina: 2,
      tamanho: 20
    });
    request.flush(page);
  });

  it('não envia a hora sem a data correspondente', () => {
    service.consultar(administrador, {
      horaInicial: '08:00', horaFinal: '18:30', dataFinal: '2026-11-30', pagina: 0, tamanho: 20
    }).subscribe();
    const request = http.expectOne('http://servidor:8080/api/logs-alteracoes/consulta');
    expect(request.request.body).toEqual({
      administrador, dataFinal: '2026-11-30', horaFinal: '18:30', pagina: 0, tamanho: 20
    });
    request.flush(page);
  });

  it('não envia campos de usuário nem de código de produto: a busca é única', () => {
    service.consultar(administrador, { busca: 'maria', pagina: 0, tamanho: 20 }).subscribe();
    const request = http.expectOne('http://servidor:8080/api/logs-alteracoes/consulta');
    const keys = Object.keys(request.request.body as object);
    expect(keys).not.toContain('usuario');
    expect(keys).not.toContain('codigoProduto');
    request.flush(page);
  });

  it('consulta o histórico pessoal com as credenciais do usuário no corpo e sem filtro de nome', () => {
    const usuario = { username: 'Maria', password: '1234' };
    service.meuHistorico(usuario, { pagina: 1, tamanho: 20 }).subscribe((result) => expect(result).toEqual(page));
    const request = http.expectOne('http://servidor:8080/api/logs-alteracoes/meu-historico');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ usuario, pagina: 1, tamanho: 20 });
    expect(request.request.urlWithParams).not.toContain('1234');
    expect(request.request.headers.keys().length).toBe(0);
    request.flush(page);
  });

  it('envia ao histórico pessoal os mesmos filtros, só os preenchidos e nunca um nome de usuário', () => {
    const usuario = { username: 'Maria', password: '1234' };
    service.meuHistorico(usuario, {
      busca: ' refri ', acao: 'ENTRADA_ESTOQUE_APP', dataInicial: '2026-11-01', horaInicial: '08:00',
      dataFinal: '2026-11-30', horaFinal: '', pagina: 0, tamanho: 20
    }).subscribe();
    const request = http.expectOne('http://servidor:8080/api/logs-alteracoes/meu-historico');
    expect(request.request.body).toEqual({
      usuario, busca: 'refri', acao: 'ENTRADA_ESTOQUE_APP', dataInicial: '2026-11-01', horaInicial: '08:00',
      dataFinal: '2026-11-30', pagina: 0, tamanho: 20
    });
    request.flush(page);
  });

  it('nunca envia filtros vazios', () => {
    service.consultar(administrador, {
      dataInicial: '', horaInicial: '', dataFinal: '', horaFinal: '', busca: '  ', pagina: 0, tamanho: 20
    }).subscribe();
    const request = http.expectOne('http://servidor:8080/api/logs-alteracoes/consulta');
    expect(Object.keys(request.request.body as object).sort()).toEqual(['administrador', 'pagina', 'tamanho']);
    request.flush(page);
  });
});
