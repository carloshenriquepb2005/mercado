import { TestBed } from '@angular/core/testing';
import { NavigationEnd, Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, throwError } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import type { AuthUser } from '../../../../core/auth/auth-user';
import { LicenseApiService } from '../../../../core/license/license-api.service';
import type { LicenseStatus } from '../../../../core/license/license-status';
import { MenuPage } from './menu.page';

describe('MenuPage', () => {
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);
  const license = jasmine.createSpyObj<LicenseApiService>('license', ['status']);
  const user = (perfil: AuthUser['perfil']): AuthUser =>
    ({ codigo: 1, username: 'Fulano', displayName: 'Fulano', perfil });
  const trial = (diasRestantes: number): LicenseStatus => ({
    situacao: 'ATIVA', ativa: true, tipo: 'TESTE', cnpj: '11222333000181', expiraEm: null,
    diasRestantes, validoAte: null, mensagem: 'Período de teste ativo.'
  });

  beforeEach(() => {
    sessionStorage.clear();
    Object.defineProperty(router, 'events', {
      value: of(new NavigationEnd(1, '/menu', '/menu')), configurable: true
    });
    router.navigateByUrl.and.resolveTo(true);
    license.status.and.returnValue(of(trial(20)));
    TestBed.configureTestingModule({
      imports: [MenuPage],
      providers: [provideIonicAngular(), { provide: Router, useValue: router },
        { provide: LicenseApiService, useValue: license }]
    });
  });

  it('abre a tela de licença pelo menu', () => {
    const fixture = TestBed.createComponent(MenuPage);
    fixture.detectChanges();
    (fixture.nativeElement.querySelector('.license-option') as HTMLButtonElement).click();
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith('/licenca');
  });

  it('avisa quando faltam 7 dias ou menos para o fim do teste', () => {
    for (const [dias, texto] of [[7, 'faltam 7 dias'], [1, 'falta 1 dia']] as const) {
      license.status.and.returnValue(of(trial(dias)));
      const fixture = TestBed.createComponent(MenuPage);
      fixture.detectChanges();
      const warning = fixture.nativeElement.querySelector('.trial-warning') as HTMLButtonElement;
      expect(warning.textContent).toContain(texto);
    }
  });

  it('não mostra o aviso com prazo longo, licença paga ou servidor sem resposta', () => {
    for (const resposta of [of(trial(8)), of({ ...trial(3), tipo: 'PAGA' as const }),
      throwError(() => new Error('offline'))]) {
      license.status.and.returnValue(resposta);
      const fixture = TestBed.createComponent(MenuPage);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('.trial-warning')).toBeNull();
    }
  });

  afterEach(() => {
    router.navigateByUrl.calls.reset();
    sessionStorage.clear();
  });

  it('pede a senha do caixa e abre a configuração do servidor quando confirmada', () => {
    const page = TestBed.createComponent(MenuPage).componentInstance;
    page.openServerConfiguration();
    expect(page.modalOpen()).toBeTrue();

    page.confirmAccess();
    expect(page.modalOpen()).toBeFalse();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/configuracao-servidor');
  });

  it('permite fechar o diálogo sem navegar', () => {
    const page = TestBed.createComponent(MenuPage).componentInstance;
    page.openServerConfiguration();
    page.closeModal();
    expect(page.modalOpen()).toBeFalse();
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('mostra o título Menu e abre o histórico pessoal direto, sem senha do caixa, para qualquer perfil', () => {
    for (const perfil of [1, 2, 3] as const) {
      router.navigateByUrl.calls.reset();
      TestBed.inject(AuthSessionService).start(user(perfil), false, '1234');
      const fixture = TestBed.createComponent(MenuPage);
      fixture.detectChanges();

      const button = fixture.nativeElement.querySelector('.history-option') as HTMLButtonElement;
      expect(fixture.nativeElement.textContent).toContain('Menu');
      expect(button.disabled).toBeFalse();
      expect(button.textContent).toContain('Meu histórico');
      button.click();
      fixture.detectChanges();

      expect(router.navigateByUrl).toHaveBeenCalledOnceWith('/menu/historico');
      expect(fixture.componentInstance.logsModalOpen()).toBeFalse();
      expect(fixture.componentInstance.modalOpen()).toBeFalse();
    }
  });

  it('exibe os logs de alterações e pede a senha do caixa antes de navegar quando o usuário é administrador', () => {
    TestBed.inject(AuthSessionService).start(user(3), false, '1234');
    const fixture = TestBed.createComponent(MenuPage);
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector('.logs-option') as HTMLButtonElement;
    expect(button).not.toBeNull();
    expect(button.textContent).toContain('Logs de alterações');
    button.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.logsModalOpen()).toBeTrue();
    expect(fixture.componentInstance.modalOpen()).toBeFalse();
    expect((fixture.nativeElement as HTMLElement).querySelector('app-cashier-password-modal')).not.toBeNull();
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('abre os logs somente depois que a senha do caixa for confirmada', () => {
    TestBed.inject(AuthSessionService).start(user(3), false, '1234');
    const page = TestBed.createComponent(MenuPage).componentInstance;
    page.openChangeLogs();

    page.confirmLogsAccess();

    expect(page.logsModalOpen()).toBeFalse();
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith('/menu/logs');
  });

  it('permite fechar o diálogo dos logs sem navegar', () => {
    TestBed.inject(AuthSessionService).start(user(3), false, '1234');
    const page = TestBed.createComponent(MenuPage).componentInstance;
    page.openChangeLogs();

    page.closeLogsModal();

    expect(page.logsModalOpen()).toBeFalse();
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('não exibe os logs de alterações para quem não é administrador e não abre nada se forem chamados', () => {
    for (const perfil of [1, 2] as const) {
      router.navigateByUrl.calls.reset();
      TestBed.inject(AuthSessionService).start(user(perfil), false, '1234');
      const fixture = TestBed.createComponent(MenuPage);
      fixture.detectChanges();

      const element = fixture.nativeElement as HTMLElement;
      expect(element.querySelector('.logs-option')).toBeNull();
      expect(element.textContent).not.toContain('Logs de alterações');
      expect(element.querySelector('.history-option')).not.toBeNull();
      fixture.componentInstance.openChangeLogs();

      expect(fixture.componentInstance.logsModalOpen()).toBeFalse();
      expect(router.navigateByUrl).not.toHaveBeenCalled();
    }
  });

  it('não exibe os logs de alterações sem usuário na sessão', () => {
    const fixture = TestBed.createComponent(MenuPage);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.logs-option')).toBeNull();
  });
});
