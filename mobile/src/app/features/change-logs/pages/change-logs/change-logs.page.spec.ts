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
  const queryAll = (root: unknown, selector: string): HTMLElement[] =>
    Array.from((root as HTMLElement).querySelectorAll<HTMLElement>(selector));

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

  it('carrega a primeira página ao abrir, com as credenciais do usuário logado', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();

    expect(api.consultar).toHaveBeenCalledOnceWith(credentials, jasmine.objectContaining({ pagina: 0, tamanho: 20 }));
    expect(fixture.componentInstance.items().length).toBe(2);
    expect(fixture.componentInstance.loading()).toBeFalse();
    expect(fixture.componentInstance.summary()).toBe('1–2 de 2');
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Refrigerante 2L');
    expect(text).toContain('Alteração de preço');
    expect(text).toContain('30/11/2026 10:15:30');
    expect(text).toContain('Preço de venda');
  });

  it('filtra pelo mês atual por padrão e informa o período aplicado', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();

    expect(api.consultar).toHaveBeenCalledOnceWith(credentials, jasmine.objectContaining({
      dataInicial: '2026-11-01', dataFinal: '2026-11-30', pagina: 0, tamanho: 20
    }));
    expect(fixture.componentInstance.advancedCount()).toBe(2);
    expect((fixture.nativeElement as HTMLElement).querySelector('.period')?.textContent)
      .toContain('01/11/2026 a 30/11/2026');
    expect((fixture.nativeElement as HTMLElement).querySelector('.advanced-button')?.classList).toContain('active');
  });

  it('mantém o período do mês ao buscar e ao trocar o filtro rápido', fakeAsync(() => {
    const logs = create();
    logs.search.setValue('maria');
    tick(400);
    logs.selectAction('ENTRADA_ESTOQUE_APP');

    expect(api.consultar.calls.allArgs().map((args) => (args[1] as unknown as Record<string, unknown>)['dataInicial']))
      .toEqual(['2026-11-01', '2026-11-01']);
  }));

  it('usa o ícone de funil no botão de filtros avançados', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement)
      .querySelector('.advanced-button ion-icon')?.getAttribute('name')).toBe('funnel-outline');
  });

  it('"Usar o mês atual" refaz o rascunho do modal, mas só aplica ao tocar em Aplicar', () => {
    const logs = create();
    logs.openAdvanced();
    logs.advancedForm.setValue({
      dataInicial: '2026-01-05', horaInicial: '08:00', dataFinal: '2026-01-06', horaFinal: '10:00'
    });
    logs.useCurrentMonth();

    expect(logs.advancedForm.getRawValue()).toEqual({
      dataInicial: '2026-11-01', horaInicial: '', dataFinal: '2026-11-30', horaFinal: ''
    });
    expect(api.consultar).not.toHaveBeenCalled();
  });

  it('"Todas as datas" remove o período, tira o aviso de período e consulta sem datas', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    api.consultar.calls.reset();

    fixture.componentInstance.openAdvanced();
    fixture.detectChanges();
    const allDates = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.actions button'))
      .find((button) => button.textContent?.includes('Todas as datas'));
    allDates?.click();
    fixture.detectChanges();

    expect(lastFilter()['dataInicial']).toBe('');
    expect(lastFilter()['dataFinal']).toBe('');
    expect(fixture.componentInstance.periodLabel()).toBe('');
    expect((fixture.nativeElement as HTMLElement).querySelector('.period')).toBeNull();
  });

  it('mostra estado vazio quando não há registros', () => {
    api.consultar.and.returnValue(of(page([])));
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();

    expect(fixture.componentInstance.summary()).toBe('');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Nenhum registro encontrado.');
  });

  it('organiza a tela em barra de pesquisa, filtros rápidos e botão de filtros avançados, sem campos soltos', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const blocks = Array.from(element.querySelector('main')!.children).map((child) => child.className.split(' ')[0]);
    expect(blocks.slice(0, 2)).toEqual(['search-bar', 'quick-row']);
    const quickRow = element.querySelector('.quick-row')!;
    expect(Array.from(quickRow.children).map((child) => child.className.split(' ')[0]))
      .toEqual(['chips', 'advanced-button']);
    expect(queryAll(quickRow, '.filter-chip').map((chip) => chip.textContent?.trim()))
      .toEqual(['Todas', 'Alteração de preço', 'Entrada no estoque']);

    expect(element.querySelectorAll('input').length).toBe(1);
    expect(element.querySelector('input#log-search')).not.toBeNull();
    expect(element.querySelector('select')).toBeNull();
    expect(element.querySelector('.modal-backdrop')).toBeNull();
  });

  it('aplica o filtro rápido de ação na hora, voltando à primeira página', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    api.consultar.calls.reset();
    const chips = queryAll(fixture.nativeElement, '.filter-chip');

    chips[2].click();
    fixture.detectChanges();

    expect(api.consultar).toHaveBeenCalledOnceWith(credentials,
      jasmine.objectContaining({ acao: 'ENTRADA_ESTOQUE_APP', pagina: 0 }));
    expect(chips[2].getAttribute('aria-pressed')).toBe('true');
    expect(chips[0].getAttribute('aria-pressed')).toBe('false');

    chips[0].click();
    fixture.detectChanges();

    expect('acao' in lastFilter()).toBeFalse();
    expect(api.consultar).toHaveBeenCalledTimes(2);
    expect(chips[0].getAttribute('aria-pressed')).toBe('true');
  });

  it('não repete a consulta ao tocar no filtro rápido que já está selecionado', () => {
    const logs = create();
    logs.selectAction('ALTERACAO_PRECO_APP');
    api.consultar.calls.reset();

    logs.selectAction('ALTERACAO_PRECO_APP');

    expect(api.consultar).not.toHaveBeenCalled();
  });

  it('aplica a busca sozinha depois de parar de digitar e envia um único texto', fakeAsync(() => {
    const logs = create();
    logs.search.setValue('  maria 789 ');

    tick(399);
    expect(api.consultar).not.toHaveBeenCalled();
    tick(1);

    expect(api.consultar).toHaveBeenCalledOnceWith(credentials,
      jasmine.objectContaining({ busca: 'maria 789', pagina: 0 }));
    const keys = Object.keys(lastFilter());
    expect(keys).not.toContain('usuario');
    expect(keys).not.toContain('codigoProduto');
  }));

  it('junta as digitações rápidas em uma só consulta e ignora mudança que não altera o texto', fakeAsync(() => {
    const logs = create();
    logs.search.setValue('m');
    tick(200);
    logs.search.setValue('ma');
    tick(200);
    logs.search.setValue('mar');
    tick(400);
    expect(api.consultar).toHaveBeenCalledTimes(1);
    expect(lastFilter()['busca']).toBe('mar');

    logs.search.setValue('mar  ');
    tick(400);
    expect(api.consultar).toHaveBeenCalledTimes(1);
  }));

  it('aplica a busca na hora com Enter, sem repetir a consulta quando o tempo de espera termina', fakeAsync(() => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    api.consultar.calls.reset();
    fixture.componentInstance.search.setValue('789');

    const form = (fixture.nativeElement as HTMLElement).querySelector('form.search-bar') as HTMLFormElement;
    form.dispatchEvent(new Event('submit', { cancelable: true }));
    expect(api.consultar).toHaveBeenCalledTimes(1);
    expect(lastFilter()['busca']).toBe('789');

    tick(400);
    expect(api.consultar).toHaveBeenCalledTimes(1);
  }));

  it('mantém ação e filtros avançados ao buscar', fakeAsync(() => {
    const logs = create();
    logs.selectAction('ENTRADA_ESTOQUE_APP');
    logs.advancedForm.patchValue({ dataInicial: '2026-11-01' });
    logs.applyAdvanced();
    logs.search.setValue('maria');
    tick(400);

    expect(lastFilter()).toEqual(jasmine.objectContaining({
      busca: 'maria', acao: 'ENTRADA_ESTOQUE_APP', dataInicial: '2026-11-01'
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

  it('abre o modal de filtros avançados pelo ícone de funil, com data e hora de início e de fim', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    (element.querySelector('.advanced-button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(fixture.componentInstance.advancedOpen()).toBeTrue();
    const dialog = element.querySelector('[role="dialog"]') as HTMLElement;
    expect(dialog.textContent).toContain('Filtros avançados');
    expect(dialog.querySelector('input[type="date"]#advanced-start-date')).not.toBeNull();
    expect(dialog.querySelector('input[type="time"]#advanced-start-time')).not.toBeNull();
    expect(dialog.querySelector('input[type="date"]#advanced-end-date')).not.toBeNull();
    expect(dialog.querySelector('input[type="time"]#advanced-end-time')).not.toBeNull();
  });

  it('aplica o período com hora, fecha o modal e mostra quantos filtros avançados estão ativos', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const logs = fixture.componentInstance;
    expect(element.querySelector('.advanced-button .badge')?.textContent?.trim()).toBe('2');

    logs.openAdvanced();
    logs.advancedForm.setValue({
      dataInicial: '2026-11-01', horaInicial: '08:00', dataFinal: '2026-11-30', horaFinal: '18:30'
    });
    api.consultar.calls.reset();
    logs.applyAdvanced();
    fixture.detectChanges();

    expect(api.consultar).toHaveBeenCalledOnceWith(credentials, jasmine.objectContaining({
      dataInicial: '2026-11-01', horaInicial: '08:00', dataFinal: '2026-11-30', horaFinal: '18:30', pagina: 0
    }));
    expect(logs.advancedOpen()).toBeFalse();
    expect(element.querySelector('.modal-backdrop')).toBeNull();
    expect(element.querySelector('.advanced-button .badge')?.textContent?.trim()).toBe('2');
    expect(element.querySelector('.advanced-button')?.classList).toContain('active');
  });

  it('permite período só com data, sem hora', () => {
    const logs = create();
    logs.openAdvanced();
    logs.advancedForm.patchValue({ dataInicial: '2026-11-30', dataFinal: '2026-11-30' });
    logs.applyAdvanced();

    expect(logs.advancedError()).toBe('');
    expect(lastFilter()).toEqual(jasmine.objectContaining({ dataInicial: '2026-11-30', dataFinal: '2026-11-30' }));
  });

  it('recusa hora sem a data correspondente e período invertido, sem consultar', () => {
    const logs = create();
    const cases: Array<[Record<string, string>, string]> = [
      [{ horaInicial: '08:00' }, 'Informe a data inicial junto com a hora inicial.'],
      [{ horaFinal: '08:00' }, 'Informe a data final junto com a hora final.'],
      [{ dataInicial: '2026-11-30', dataFinal: '2026-11-01' }, 'O início do período não pode ser posterior ao fim.'],
      [{ dataInicial: '2026-11-30', horaInicial: '18:00', dataFinal: '2026-11-30', horaFinal: '08:00' },
        'O início do período não pode ser posterior ao fim.']
    ];
    for (const [values, message] of cases) {
      logs.openAdvanced();
      logs.advancedForm.setValue({ ...NO_PERIOD, ...values });
      logs.applyAdvanced();

      expect(logs.advancedError()).withContext(message).toBe(message);
      expect(logs.advancedOpen()).toBeTrue();
      expect(api.consultar).not.toHaveBeenCalled();
      logs.closeAdvanced();
    }
  });

  it('mostra a mensagem de erro dentro do modal', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    fixture.componentInstance.openAdvanced();
    fixture.componentInstance.advancedForm.setValue({ ...NO_PERIOD, horaInicial: '08:00' });
    fixture.componentInstance.applyAdvanced();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.modal-error')?.textContent)
      .toContain('data inicial');
  });

  it('descarta o rascunho ao fechar o modal sem aplicar', () => {
    const logs = create();
    logs.openAdvanced();
    logs.advancedForm.patchValue({ dataInicial: '2026-11-01', dataFinal: '2026-11-30' });
    logs.applyAdvanced();
    api.consultar.calls.reset();

    logs.openAdvanced();
    logs.advancedForm.patchValue({ dataInicial: '2020-01-01', horaFinal: '10:00' });
    logs.closeAdvanced();
    logs.openAdvanced();

    expect(api.consultar).not.toHaveBeenCalled();
    expect(logs.advancedForm.getRawValue()).toEqual({
      dataInicial: '2026-11-01', horaInicial: '', dataFinal: '2026-11-30', horaFinal: ''
    });
    expect(logs.advancedError()).toBe('');
  });

  it('limpa os filtros avançados, fecha o modal e recarrega a lista', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    const logs = fixture.componentInstance;
    logs.openAdvanced();
    logs.advancedForm.patchValue({ dataInicial: '2026-11-01', horaInicial: '08:00' });
    logs.applyAdvanced();
    api.consultar.calls.reset();

    logs.openAdvanced();
    logs.clearAdvanced();
    fixture.detectChanges();

    expect(logs.advancedOpen()).toBeFalse();
    expect(logs.advancedCount()).toBe(0);
    expect(api.consultar).toHaveBeenCalledOnceWith(credentials,
      { busca: '', dataInicial: '', horaInicial: '', dataFinal: '', horaFinal: '', pagina: 0, tamanho: 20 });
    expect((fixture.nativeElement as HTMLElement).querySelector('.advanced-button .badge')).toBeNull();
  });

  it('fecha o modal ao tocar fora dele, mas não ao tocar dentro', () => {
    const fixture = TestBed.createComponent(ChangeLogsPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    fixture.componentInstance.openAdvanced();
    fixture.detectChanges();

    (element.querySelector('.advanced-modal') as HTMLElement).click();
    expect(fixture.componentInstance.advancedOpen()).toBeTrue();

    (element.querySelector('.modal-backdrop') as HTMLElement).click();
    expect(fixture.componentInstance.advancedOpen()).toBeFalse();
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
