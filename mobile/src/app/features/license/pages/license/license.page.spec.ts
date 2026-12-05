import { TestBed } from '@angular/core/testing';
import { NavigationEnd, Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, throwError } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { LicenseApiService } from '../../../../core/license/license-api.service';
import type { LicenseStatus } from '../../../../core/license/license-status';
import { LicensePage } from './license.page';

describe('LicensePage', () => {
  const api = jasmine.createSpyObj<LicenseApiService>('api', ['status', 'activateTrial', 'sync']);
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);
  const session = jasmine.createSpyObj<AuthSessionService>('session', ['isAuthenticated']);
  const notifications = jasmine.createSpyObj<NotificationService>('notifications', ['show']);

  const status = (parcial: Partial<LicenseStatus> = {}): LicenseStatus => ({
    situacao: 'ATIVA', ativa: true, tipo: 'TESTE', cnpj: '11222333000181', expiraEm: '2027-01-02T00:00:00-03:00',
    diasRestantes: 30, validoAte: '2026-12-10T00:00:00-03:00', mensagem: 'Período de teste ativo.', ...parcial
  });
  const notActivated = status({
    situacao: 'NAO_ATIVADA', ativa: false, tipo: null, cnpj: null, expiraEm: null, diasRestantes: null,
    validoAte: null, mensagem: 'A licença deste servidor ainda não foi ativada.'
  });

  const create = (initial: LicenseStatus = notActivated) => {
    api.status.and.returnValue(of(initial));
    const fixture = TestBed.createComponent(LicensePage);
    fixture.detectChanges();
    return fixture;
  };

  const fill = (page: LicensePage, cnpj = '11222333000181'): void => {
    page.updateCnpj({ target: { value: cnpj } } as unknown as Event);
    page.form.patchValue({ email: 'contato@mercado.com.br', username: 'Admin', password: 'segredo' });
  };

  beforeEach(() => {
    api.status.calls.reset();
    api.activateTrial.calls.reset();
    api.sync.calls.reset();
    router.navigateByUrl.calls.reset();
    notifications.show.calls.reset();
    router.navigateByUrl.and.resolveTo(true);
    notifications.show.and.resolveTo();
    session.isAuthenticated.and.returnValue(false);
    Object.defineProperty(router, 'events', {
      value: of(new NavigationEnd(1, '/licenca', '/licenca')), configurable: true
    });
    TestBed.configureTestingModule({
      imports: [LicensePage],
      providers: [provideIonicAngular(),
        { provide: LicenseApiService, useValue: api },
        { provide: Router, useValue: router },
        { provide: AuthSessionService, useValue: session },
        { provide: NotificationService, useValue: notifications }]
    });
  });

  it('mostra o formulário de ativação quando a licença não foi ativada', () => {
    const fixture = create();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('Licença não ativada');
    expect(element.textContent).toContain('Ativar teste grátis de 30 dias');
    expect(fixture.componentInstance.canSync()).toBeFalse();
    expect(fixture.componentInstance.backHref()).toBeNull();
  });

  it('ativa o teste com CNPJ mascarado e credenciais do administrador', () => {
    const fixture = create();
    const page = fixture.componentInstance;
    api.activateTrial.and.returnValue(of(status()));
    fill(page);

    expect(page.form.controls.cnpj.value).toBe('11.222.333/0001-81');
    page.activate();

    expect(api.activateTrial).toHaveBeenCalledOnceWith({
      cnpj: '11.222.333/0001-81', email: 'contato@mercado.com.br',
      administrador: { username: 'Admin', password: 'segredo' }
    });
    expect(page.status()?.situacao).toBe('ATIVA');
    expect(page.form.controls.password.value).toBe('');
    expect(notifications.show).toHaveBeenCalledWith('Licença ativada com sucesso!', { color: 'success' });
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Faltam 30 dias');
  });

  it('não chama o servidor com o formulário incompleto', () => {
    const page = create().componentInstance;
    fill(page, '1122233300018');
    page.activate();
    expect(api.activateTrial).not.toHaveBeenCalled();
    expect(page.formError()).toContain('CNPJ completo');
  });

  it('mostra a recusa do servidor de licenças', () => {
    const page = create().componentInstance;
    api.activateTrial.and.returnValue(throwError(() =>
      new AppError(409, 'Este CNPJ já utilizou o período de teste.')));
    fill(page);
    page.activate();
    expect(page.formError()).toBe('Este CNPJ já utilizou o período de teste.');
    expect(page.submitting()).toBeFalse();

    api.activateTrial.and.returnValue(throwError(() => new Error('inesperado')));
    page.activate();
    expect(page.formError()).toBe('Não foi possível ativar a licença.');
  });

  it('não notifica sucesso se a licença ativada não estiver ativa', () => {
    const page = create().componentInstance;
    api.activateTrial.and.returnValue(of(status({ situacao: 'RELOGIO_INCONSISTENTE', ativa: false })));
    fill(page);
    page.activate();
    expect(notifications.show).not.toHaveBeenCalled();
    expect(page.title()).toBe('Relógio do servidor incorreto');
  });

  it('confirma a licença na hora e informa o resultado', () => {
    const page = create(status({ situacao: 'EXPIRADA', ativa: false, diasRestantes: 0,
      mensagem: 'O período de teste terminou.' })).componentInstance;
    expect(page.title()).toBe('Período de teste encerrado');
    expect(page.canActivate()).toBeFalse();
    expect(page.canSync()).toBeTrue();

    api.sync.and.returnValue(of(status({ tipo: 'PAGA', expiraEm: null, diasRestantes: null })));
    page.sync();
    expect(notifications.show).toHaveBeenCalledWith('Licença confirmada.', { color: 'success' });
    expect(page.title()).toBe('Licença ativa');

    api.sync.and.returnValue(of(status({ situacao: 'REVOGADA', ativa: false, mensagem: 'Bloqueada.' })));
    page.sync();
    expect(notifications.show).toHaveBeenCalledWith('Bloqueada.', { color: 'danger' });

    api.sync.and.returnValue(throwError(() => new AppError(503, 'Sem internet no servidor.')));
    page.sync();
    expect(notifications.show).toHaveBeenCalledWith('Sem internet no servidor.', { color: 'danger' });
    expect(page.syncing()).toBeFalse();
  });

  it('continua para o login ou para a home conforme a sessão', async () => {
    const page = create(status()).componentInstance;
    await page.continue();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });

    session.isAuthenticated.and.returnValue(true);
    await page.continue();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/home', { replaceUrl: true });
    expect(create(status()).componentInstance.backHref()).toBe('/menu');
  });

  it('permite tentar de novo quando o servidor não responde', () => {
    api.status.and.returnValue(throwError(() => new AppError(0, 'Não foi possível conectar ao servidor.')));
    const fixture = TestBed.createComponent(LicensePage);
    fixture.detectChanges();
    expect(fixture.componentInstance.loadError()).toBe('Não foi possível conectar ao servidor.');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Servidor indisponível');

    api.status.and.returnValue(throwError(() => new Error('x')));
    fixture.componentInstance.load();
    expect(fixture.componentInstance.loadError()).toBe('Não foi possível consultar a licença do servidor.');

    api.status.and.returnValue(of(status()));
    fixture.componentInstance.load();
    expect(fixture.componentInstance.loadError()).toBeNull();
    expect(fixture.componentInstance.loading()).toBeFalse();
  });

  it('formata datas, CNPJ e alterna a exibição da senha', () => {
    const page = create().componentInstance;
    expect(page.formatDate('2027-01-02T00:00:00-03:00')).toBe('02/01/2027');
    expect(page.formatDate(null)).toBe('—');
    expect(page.formatDate('invalida')).toBe('—');
    expect(page.formatCnpj('12ABC34501DE35')).toBe('12.ABC.345/01DE-35');
    expect(page.formatCnpj(null)).toBe('—');
    page.togglePassword();
    expect(page.showPassword()).toBeTrue();
  });

  it('mostra o título padrão de cada situação', () => {
    const page = create().componentInstance;
    page.status.set(null);
    expect(page.title()).toBe('Licença');
    page.status.set(status({ situacao: 'INVALIDA', ativa: false }));
    expect(page.title()).toBe('Licença inválida');
    expect(page.canActivate()).toBeTrue();
    page.status.set(status({ situacao: 'EXPIRADA', ativa: false, tipo: 'PAGA' }));
    expect(page.title()).toBe('Licença expirada');
  });
});
