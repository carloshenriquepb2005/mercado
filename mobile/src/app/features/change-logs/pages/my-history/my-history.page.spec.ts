import { TestBed } from '@angular/core/testing';
import { NavigationEnd, Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, Subject, throwError } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { ChangeLogApiService } from '../../data-access/change-log-api.service';
import type { LogAlteracao, PaginaLogs } from '../../models/change-log';
import { MyHistoryPage } from './my-history.page';

describe('MyHistoryPage', () => {
  const credentials = { username: 'Maria', password: '1234' };
  const row = (id: number, overrides: Partial<LogAlteracao> = {}): LogAlteracao => ({
    id,
    dataHora: '2026-11-30T10:15:30',
    usuario: 'MARIA',
    tabela: 'produtos',
    codigoProduto: '7890000000001',
    descricaoProduto: 'Refrigerante 2L',
    acao: 'ALTERACAO_PRECO_APP',
    campo: 'PRECO_UNITARIO',
    valorAntigo: '9.50',
    valorNovo: '10.50',
    ...overrides
  });
  const page = (itens: LogAlteracao[], pagina = 0, totalPaginas = 1): PaginaLogs =>
    ({ itens, pagina, tamanho: 20, totalElementos: itens.length, totalPaginas });

  const api = jasmine.createSpyObj<ChangeLogApiService>('api', ['meuHistorico']);
  const session = jasmine.createSpyObj<AuthSessionService>('session', ['userCredentials', 'end']);
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);
  const notifications = jasmine.createSpyObj<NotificationService>('notifications', ['show']);

  const text = (fixture: { nativeElement: unknown }): string => (fixture.nativeElement as HTMLElement).textContent ?? '';

  beforeEach(() => {
    Object.defineProperty(router, 'events', {
      value: of(new NavigationEnd(1, '/menu/historico', '/menu/historico')), configurable: true
    });
    api.meuHistorico.and.returnValue(of(page([row(1)])));
    session.userCredentials.and.returnValue(credentials);
    router.navigateByUrl.and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [MyHistoryPage],
      providers: [provideIonicAngular(),
        { provide: ChangeLogApiService, useValue: api },
        { provide: AuthSessionService, useValue: session },
        { provide: Router, useValue: router },
        { provide: NotificationService, useValue: notifications }]
    });
  });

  afterEach(() => {
    api.meuHistorico.calls.reset();
    session.userCredentials.calls.reset();
    session.end.calls.reset();
    router.navigateByUrl.calls.reset();
    notifications.show.calls.reset();
  });

  it('carrega a primeira página ao abrir, com as credenciais do usuário logado', () => {
    const fixture = TestBed.createComponent(MyHistoryPage);
    fixture.detectChanges();

    expect(api.meuHistorico).toHaveBeenCalledOnceWith(credentials, 0, 20);
    expect(fixture.componentInstance.groups().length).toBe(1);
    expect(fixture.componentInstance.loading()).toBeFalse();
    expect(fixture.componentInstance.hasMore()).toBeFalse();
    const content = text(fixture);
    expect(content).toContain('30/11/2026 10:15:30');
    expect(content).toContain('Refrigerante 2L');
    expect(content).toContain('Alteração de preço');
    expect(content).toContain('Preço de venda');
    expect(content).toContain('R$');
    expect(content).not.toContain('Carregar mais');
  });

  it('mostra num só cartão todos os campos que mudaram na mesma operação', () => {
    api.meuHistorico.and.returnValue(of(page([
      row(3, { acao: 'ENTRADA_ESTOQUE_APP', campo: 'DATA_VENCIMENTO', valorAntigo: null, valorNovo: '2027-03-15' }),
      row(2, { acao: 'ENTRADA_ESTOQUE_APP', campo: 'PRECO_CUSTO', valorAntigo: '6.90', valorNovo: '7.35' }),
      row(1, { acao: 'ENTRADA_ESTOQUE_APP', campo: 'ESTOQUE_ATUAL', valorAntigo: '18.500', valorNovo: '31.000' })
    ])));
    const fixture = TestBed.createComponent(MyHistoryPage);
    fixture.detectChanges();

    const content = text(fixture);
    expect(fixture.componentInstance.groups().length).toBe(1);
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('.history-card').length).toBe(1);
    expect(content).toContain('Entrada no estoque');
    expect(content).toContain('Estoque');
    expect(content).toContain('18,500');
    expect(content).toContain('31,000');
    expect(content).toContain('Preço de custo');
    expect(content).toContain('Vencimento');
    expect(content).toContain('15/03/2027');
  });

  it('mostra o estado vazio quando o usuário ainda não fez alterações', () => {
    api.meuHistorico.and.returnValue(of(page([])));
    const fixture = TestBed.createComponent(MyHistoryPage);
    fixture.detectChanges();

    expect(text(fixture)).toContain('Você ainda não fez alterações.');
  });

  it('carrega mais páginas anexando à lista e junta a operação dividida entre páginas', () => {
    api.meuHistorico.and.returnValues(
      of(page([row(5, { dataHora: '2026-11-30T12:00:00' }), row(3, { campo: 'PRECO_CUSTO' })], 0, 2)),
      of(page([row(2, { campo: 'ESTOQUE_ATUAL' }), row(1, { dataHora: '2026-11-01T08:00:00' })], 1, 2)));
    const fixture = TestBed.createComponent(MyHistoryPage);
    fixture.detectChanges();
    expect(fixture.componentInstance.hasMore()).toBeTrue();
    expect(text(fixture)).toContain('Carregar mais');

    fixture.componentInstance.loadNext();
    fixture.detectChanges();

    expect(api.meuHistorico.calls.allArgs()).toEqual([[credentials, 0, 20], [credentials, 1, 20]]);
    expect(fixture.componentInstance.groups().map((group) => group.changes.length)).toEqual([1, 2, 1]);
    expect(fixture.componentInstance.hasMore()).toBeFalse();
    expect(text(fixture)).not.toContain('Carregar mais');
  });

  it('não dispara outra consulta enquanto uma está em andamento', () => {
    const pending = new Subject<PaginaLogs>();
    api.meuHistorico.and.returnValue(pending);
    const logs = TestBed.createComponent(MyHistoryPage).componentInstance;
    logs.loadNext();
    logs.loadNext();

    expect(api.meuHistorico).toHaveBeenCalledTimes(1);
    expect(logs.loading()).toBeTrue();
    pending.complete();
  });

  it('traduz o erro 401 e propaga a mensagem dos demais', () => {
    const cases: Array<[number, string]> = [
      [401, 'Não foi possível validar seu usuário. Entre novamente para continuar.'],
      [503, 'Servidor ou banco de dados indisponível.']
    ];
    for (const [status, message] of cases) {
      api.meuHistorico.and.returnValue(throwError(() => new AppError(status, 'Servidor ou banco de dados indisponível.')));
      const logs = TestBed.createComponent(MyHistoryPage).componentInstance;
      logs.loadNext();

      expect(logs.errorMessage()).toBe(message);
      expect(logs.loading()).toBeFalse();
    }
  });

  it('usa mensagem genérica para erro desconhecido', () => {
    api.meuHistorico.and.returnValue(throwError(() => new Error('falha')));
    const logs = TestBed.createComponent(MyHistoryPage).componentInstance;
    logs.loadNext();

    expect(logs.errorMessage()).toBe('Não foi possível carregar seu histórico.');
  });

  it('mantém a lista e tenta de novo a mesma página quando o carregamento de mais falha', () => {
    api.meuHistorico.and.returnValues(
      of(page([row(2)], 0, 2)),
      throwError(() => new AppError(503, 'Servidor ou banco de dados indisponível.')),
      of(page([row(1, { dataHora: '2026-11-01T08:00:00' })], 1, 2)));
    const fixture = TestBed.createComponent(MyHistoryPage);
    fixture.detectChanges();

    fixture.componentInstance.loadNext();
    fixture.detectChanges();
    expect(fixture.componentInstance.groups().length).toBe(1);
    expect(fixture.componentInstance.errorMessage()).not.toBe('');

    (fixture.nativeElement.querySelector('.state .secondary') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(api.meuHistorico.calls.allArgs().map((args) => args[1])).toEqual([0, 1, 1]);
    expect(fixture.componentInstance.errorMessage()).toBe('');
    expect(fixture.componentInstance.groups().length).toBe(2);
  });

  it('pede novo login quando a senha da sessão se perdeu, sem chamar a API', () => {
    session.userCredentials.and.returnValue(null);
    const logs = TestBed.createComponent(MyHistoryPage).componentInstance;
    logs.loadNext();

    expect(api.meuHistorico).not.toHaveBeenCalled();
    expect(session.end).toHaveBeenCalled();
    expect(notifications.show).toHaveBeenCalled();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });
  });

  it('mostra o rótulo da ação de estoque', () => {
    const logs = TestBed.createComponent(MyHistoryPage).componentInstance;

    expect(logs.actionLabel('ENTRADA_ESTOQUE_APP')).toBe('Entrada no estoque');
  });
});
