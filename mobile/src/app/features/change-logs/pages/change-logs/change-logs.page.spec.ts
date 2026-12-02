import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { NavigationEnd, Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, Subject, throwError } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { ChangeLogApiService } from '../../data-access/change-log-api.service';
import type { LogAlteracao, PaginaLogs } from '../../models/change-log';
import { CURRENT_DATE, NO_PERIOD } from '../../utils/change-log-period.util';
import { ChangeLogsPage } from './change-logs.page';

describe('ChangeLogsPage', () => {
  const credentials = { username: 'Admin', password: 'segredo' };
  const log = (id: number, overrides: Partial<LogAlteracao> = {}): LogAlteracao => ({
    id,
    dataHora: '2026-11-30T10:15:30',
    usuario: 'MARIA',
    tabela: 'produtos',
    codigoProduto: '7891234567890',
    descricaoProduto: 'Refrigerante 2L',
    acao: 'ALTERACAO_PRECO_APP',
    campo: 'PRECO_UNITARIO',
    valorAntigo: '9.50',
    valorNovo: '10.50',
    ...overrides
  });
  const page = (itens: LogAlteracao[], pagina = 0, totalPaginas = 1, totalElementos = itens.length): PaginaLogs =>
    ({ itens, pagina, tamanho: 20, totalElementos, totalPaginas });

  const api = jasmine.createSpyObj<ChangeLogApiService>('api', ['consultar']);
  const session = jasmine.createSpyObj<AuthSessionService>('session', ['userCredentials', 'end']);
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);
  const notifications = jasmine.createSpyObj<NotificationService>('notifications', ['show']);

  const create = (): ChangeLogsPage => TestBed.createComponent(ChangeLogsPage).componentInstance;
  const lastFilter = (): Record<string, unknown> =>
    api.consultar.calls.mostRecent().args[1] as unknown as Record<string, unknown>;

  beforeEach(() => {
    Object.defineProperty(router, 'events', {
      value: of(new NavigationEnd(1, '/menu/logs', '/menu/logs')), configurable: true
    });
    api.consultar.and.returnValue(of(page([log(2), log(1)])));
    session.userCredentials.and.returnValue(credentials);
    router.navigateByUrl.and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [ChangeLogsPage],
      providers: [provideIonicAngular(),
        { provide: ChangeLogApiService, useValue: api },
        { provide: AuthSessionService, useValue: session },
        { provide: Router, useValue: router },
        { provide: CURRENT_DATE, useValue: () => new Date(2026, 10, 15, 12) },
        { provide: NotificationService, useValue: notifications }]
    });
  });

  afterEach(() => {
    api.consultar.calls.reset();
    session.userCredentials.calls.reset();
    session.end.calls.reset();
    router.navigateByUrl.calls.reset();
    notifications.show.calls.reset();
  });

  it('carrega a primeira página ao abrir, filtrando pelo mês atual, com as credenciais do usuário logado', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();

    expect(api.consultar).toHaveBeenCalledOnceWith(credentials, {
      busca: '', dataInicial: '2026-11-01', horaInicial: '', dataFinal: '2026-11-30', horaFinal: '',
      pagina: 0, tamanho: 20
    });
    expect(fixture.componentInstance.items().length).toBe(2);
    expect(fixture.componentInstance.loading()).toBeFalse();
    expect(fixture.componentInstance.summary()).toBe('1–2 de 2');
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Refrigerante 2L');
    expect(text).toContain('Alteração de preço');
    expect(text).toContain('30/11/2026 10:15:30');
    expect(text).toContain('Preço de venda');
  });

  it('mostra os filtros acima da lista, com a busca por usuário, código ou produto', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('main')!.firstElementChild?.tagName.toLowerCase()).toBe('app-log-filters');
    expect((element.querySelector('input#log-search') as HTMLInputElement).placeholder)
      .toBe('Buscar por usuário, código ou produto');
    expect(element.querySelector('.period')?.textContent).toContain('01/11/2026 a 30/11/2026');
  });

  it('mostra estado vazio quando não há registros', () => {
    api.consultar.and.returnValue(of(page([])));
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();

    expect(fixture.componentInstance.summary()).toBe('');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Nenhum registro encontrado.');
  });

  it('consulta a primeira página com busca, ação e período novos', () => {
    api.consultar.and.returnValue(of(page([log(1)], 2, 3, 41)));
    const logs = create();
    logs.load(2);

    logs.onFiltersChange({
      busca: 'maria', acao: 'ENTRADA_ESTOQUE_APP',
      period: { dataInicial: '2026-11-01', horaInicial: '08:00', dataFinal: '2026-11-30', horaFinal: '18:30' }
    });

    expect(lastFilter()).toEqual({
      busca: 'maria', acao: 'ENTRADA_ESTOQUE_APP', dataInicial: '2026-11-01', horaInicial: '08:00',
      dataFinal: '2026-11-30', horaFinal: '18:30', pagina: 0, tamanho: 20
    });
  });

  it('não envia a ação quando "Todas" está selecionada', () => {
    const logs = create();

    logs.onFiltersChange({ busca: '', acao: '', period: NO_PERIOD });

    expect('acao' in lastFilter()).toBeFalse();
  });

  it('consulta quando os filtros mudam na tela: filtro rápido e busca', fakeAsync(() => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    api.consultar.calls.reset();
    const element = fixture.nativeElement as HTMLElement;

    element.querySelectorAll<HTMLButtonElement>('.filter-chip')[2].click();
    fixture.detectChanges();
    expect(lastFilter()).toEqual(jasmine.objectContaining({ acao: 'ENTRADA_ESTOQUE_APP', pagina: 0 }));

    const input = element.querySelector('input#log-search') as HTMLInputElement;
    input.value = 'refri';
    input.dispatchEvent(new Event('input'));
    tick(400);
    fixture.detectChanges();

    expect(api.consultar).toHaveBeenCalledTimes(2);
    expect(lastFilter()).toEqual(jasmine.objectContaining({
      busca: 'refri', acao: 'ENTRADA_ESTOQUE_APP', dataInicial: '2026-11-01'
    }));
  }));

  it('descarta a resposta de uma consulta antiga quando uma nova é feita', () => {
    const first = new Subject<PaginaLogs>();
    const second = new Subject<PaginaLogs>();
    api.consultar.and.returnValues(first, second);
    const logs = create();

    logs.load(0);
    logs.load(0);
    first.next(page([log(100)]));
    expect(logs.items()).toEqual([]);

    second.next(page([log(200)]));
    second.complete();
    expect(logs.items().map((item) => item.id)).toEqual([200]);
    expect(logs.loading()).toBeFalse();
  });

  it('navega entre as páginas respeitando os limites', () => {
    api.consultar.and.returnValue(of(page([log(1)], 1, 3, 41)));
    const logs = create();
    logs.load(1);
    api.consultar.calls.reset();

    logs.nextPage();
    expect(lastFilter()['pagina']).toBe(2);

    api.consultar.and.returnValue(of(page([log(1)], 2, 3, 41)));
    logs.load(2);
    api.consultar.calls.reset();
    logs.nextPage();
    expect(api.consultar).not.toHaveBeenCalled();

    api.consultar.and.returnValue(of(page([log(1)], 0, 3, 41)));
    logs.load(0);
    api.consultar.calls.reset();
    logs.previousPage();
    expect(api.consultar).not.toHaveBeenCalled();
  });

  it('volta uma página', () => {
    api.consultar.and.returnValue(of(page([log(1)], 1, 3, 41)));
    const logs = create();
    logs.load(1);
    api.consultar.calls.reset();

    logs.previousPage();

    expect(lastFilter()['pagina']).toBe(0);
  });

  it('não troca de página enquanto outra consulta está em andamento', () => {
    api.consultar.and.returnValue(of(page([log(1)], 1, 3, 41)));
    const logs = create();
    logs.load(1);
    const pending = new Subject<PaginaLogs>();
    api.consultar.and.returnValue(pending);
    logs.load(1);
    api.consultar.calls.reset();

    logs.nextPage();
    logs.previousPage();

    expect(logs.loading()).toBeTrue();
    expect(api.consultar).not.toHaveBeenCalled();
    pending.complete();
  });

  it('exibe o rodapé de paginação só quando há mais de uma página', () => {
    api.consultar.and.returnValue(of(page([log(1)], 0, 3, 41)));
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Página 1 de 3');
  });

  it('traduz erros 401 e 403 e propaga a mensagem dos demais', () => {
    const cases: Array<[number, string]> = [
      [401, 'Não foi possível validar o administrador. Entre novamente para continuar.'],
      [403, 'Você não tem permissão para ver os logs.'],
      [503, 'Servidor ou banco de dados indisponível.']
    ];
    for (const [status, message] of cases) {
      api.consultar.and.returnValue(throwError(() => new AppError(status, 'Servidor ou banco de dados indisponível.')));
      const logs = create();
      logs.load(0);

      expect(logs.errorMessage()).toBe(message);
      expect(logs.loading()).toBeFalse();
    }
  });

  it('usa mensagem genérica para erro desconhecido', () => {
    api.consultar.and.returnValue(throwError(() => new Error('falha')));
    const logs = create();
    logs.load(0);

    expect(logs.errorMessage()).toBe('Não foi possível carregar os logs.');
  });

  it('permite tentar novamente após erro', () => {
    api.consultar.and.returnValue(throwError(() => new AppError(503, 'Servidor ou banco de dados indisponível.')));
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    api.consultar.and.returnValue(of(page([log(1)])));

    (fixture.nativeElement.querySelector('.state .secondary') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(fixture.componentInstance.errorMessage()).toBe('');
    expect(fixture.componentInstance.items().length).toBe(1);
  });

  it('pede novo login quando a senha da sessão se perdeu, sem chamar a API', () => {
    session.userCredentials.and.returnValue(null);
    const logs = create();
    logs.load(0);

    expect(api.consultar).not.toHaveBeenCalled();
    expect(session.end).toHaveBeenCalled();
    expect(notifications.show).toHaveBeenCalled();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });
  });

  it('mostra o rótulo da ação em estoque', () => {
    const logs = create();

    expect(logs.actionLabel('ENTRADA_ESTOQUE_APP')).toBe('Entrada no estoque');
  });
});
