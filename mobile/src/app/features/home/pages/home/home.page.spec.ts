import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Platform, provideIonicAngular } from '@ionic/angular/standalone';
import { of } from 'rxjs';
import type { Subscription } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { ConnectivityService } from '../../../../core/connectivity/connectivity.service';
import { SettingsAccessService } from '../../../../core/config/settings-access.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { ConfigurationApiService } from '../../../settings/data-access/configuration-api.service';
import { HomePage } from './home.page';

describe('HomePage', () => {
  const connectivity = {
    state: signal<'checking' | 'online' | 'offline'>('online'),
    check: jasmine.createSpy().and.returnValue(of(true))
  };
  const attendant = { displayName: 'Atendente', perfil: 1 };
  const administrator = { displayName: 'Admin', perfil: 3 };
  const session = {
    user: signal<{ displayName: string; perfil: number }>(attendant),
    end: jasmine.createSpy()
  };
  const configurationApi = jasmine.createSpyObj<ConfigurationApiService>('configurationApi',
    ['validateCashierPassword']);
  const access = jasmine.createSpyObj<SettingsAccessService>('access', ['unlock']);
  const notifications = jasmine.createSpyObj<NotificationService>('notifications', ['show']);
  const backSubscription = jasmine.createSpyObj<Subscription>('backSubscription', ['unsubscribe']);
  const backButton = {
    subscribeWithPriority: jasmine.createSpy().and.returnValue(backSubscription)
  };
  const platform = { backButton };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HomePage],
      providers: [provideIonicAngular(), provideRouter([]),
        { provide: ConnectivityService, useValue: connectivity },
        { provide: AuthSessionService, useValue: session },
        { provide: NotificationService, useValue: notifications },
        { provide: ConfigurationApiService, useValue: configurationApi },
        { provide: SettingsAccessService, useValue: access },
        { provide: Platform, useValue: platform }]
    });
    session.user.set(attendant);
    session.end.calls.reset();
    backButton.subscribeWithPriority.calls.reset();
    backSubscription.unsubscribe.calls.reset();
  });

  it('destaca consulta de estoque e mantém alterar preço como ação compacta', () => {
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();

    const links = Array.from(fixture.nativeElement.querySelectorAll('a')) as HTMLAnchorElement[];
    const stockLink = links.find((link) => link.textContent?.includes('Consulta de Estoque'));
    const priceLink = links.find((link) => link.textContent?.includes('Alterar Preço'));

    expect(stockLink?.classList).toContain('featured');
    expect(stockLink?.getAttribute('href')).toBe('/scanner/consulta');
    expect(priceLink?.classList).toContain('compact');
    expect(priceLink?.getAttribute('href')).toBe('/scanner/alteracao');
    expect(fixture.nativeElement.querySelector('.sync-card')).toBeNull();
  });

  it('exibe o card ativo Entrada no Estoque no lugar de Etiquetas', () => {
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();

    const links = Array.from(fixture.nativeElement.querySelectorAll('a')) as HTMLAnchorElement[];
    const entryLink = links.find((link) => link.textContent?.includes('Entrada no Estoque'));
    const text = (fixture.nativeElement.querySelector('.bento-grid') as HTMLElement).textContent as string;

    expect(entryLink?.getAttribute('href')).toBe('/scanner/entrada');
    expect(entryLink?.classList).toContain('compact');
    expect(text).not.toContain('Etiquetas');
    expect(text).toContain('Inventário');
  });

  it('não exibe o card de configurações nem o cadastro de usuário para perfis diferentes de 3', () => {
    for (const perfil of [1, 2]) {
      session.user.set({ displayName: 'Atendente', perfil });
      const fixture = TestBed.createComponent(HomePage);
      fixture.detectChanges();

      const text = (fixture.nativeElement.querySelector('.bento-grid') as HTMLElement).textContent as string;
      expect(text).not.toContain('Cadastro de usuário');
      expect(text).not.toContain('Configurações');
      expect(fixture.componentInstance.isAdministrator()).toBeFalse();
    }
  });

  it('exibe o cadastro de usuário no lugar de Configurações para o perfil 3 e pede a senha do caixa', () => {
    session.user.set(administrator);
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();

    const grid = fixture.nativeElement.querySelector('.bento-grid') as HTMLElement;
    expect(grid.textContent).toContain('Cadastro de usuário');
    expect(grid.textContent).not.toContain('Configurações');
    expect(fixture.nativeElement.querySelector('app-cashier-password-modal')).toBeNull();

    const card = Array.from(grid.querySelectorAll('button'))
      .find((button) => button.textContent?.includes('Cadastro de usuário')) as HTMLButtonElement;
    card.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.registrationModalOpen()).toBeTrue();
    expect(fixture.nativeElement.querySelector('app-cashier-password-modal')).not.toBeNull();
  });

  it('abre o cadastro de usuário somente depois da senha do caixa', () => {
    const navigate = spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    session.user.set(administrator);
    const page = TestBed.createComponent(HomePage).componentInstance;
    page.openUserRegistration();
    expect(navigate).not.toHaveBeenCalled();

    page.confirmUserRegistrationAccess();
    expect(page.registrationModalOpen()).toBeFalse();
    expect(navigate).toHaveBeenCalledWith('/cadastro-usuario');
  });

  it('ignora o pedido de cadastro de usuário para quem não é administrador', () => {
    const page = TestBed.createComponent(HomePage).componentInstance;
    page.openUserRegistration();
    expect(page.registrationModalOpen()).toBeFalse();
  });

  it('fecha o diálogo da senha do caixa com o botão voltar e ao sair da página', () => {
    session.user.set(administrator);
    const page = TestBed.createComponent(HomePage).componentInstance;
    page.ionViewDidEnter();
    const handleBackButton = backButton.subscribeWithPriority.calls.mostRecent().args[1];

    page.openUserRegistration();
    handleBackButton(() => undefined);
    expect(page.registrationModalOpen()).toBeFalse();
    expect(page.logoutModalOpen()).toBeFalse();

    page.openUserRegistration();
    page.ionViewWillLeave();
    expect(page.registrationModalOpen()).toBeFalse();
  });

  it('solicita confirmação antes de encerrar a sessão pelo botão', () => {
    spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();

    (fixture.nativeElement.querySelector('.logout') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.logout-modal')).not.toBeNull();
    expect(session.end).not.toHaveBeenCalled();

    (fixture.nativeElement.querySelector('.confirm-logout') as HTMLButtonElement).click();
    expect(session.end).toHaveBeenCalledTimes(1);
  });

  it('abre a confirmação ao usar o botão voltar do celular na Home', () => {
    const fixture = TestBed.createComponent(HomePage);
    const page = fixture.componentInstance;
    page.ionViewDidEnter();

    expect(backButton.subscribeWithPriority).toHaveBeenCalledWith(10, jasmine.any(Function));
    const handleBackButton = backButton.subscribeWithPriority.calls.mostRecent().args[1];
    handleBackButton(() => undefined);

    expect(page.logoutModalOpen()).toBeTrue();
    expect(session.end).not.toHaveBeenCalled();
  });

  it('cancela a saída sem encerrar a sessão', () => {
    const fixture = TestBed.createComponent(HomePage);
    const page = fixture.componentInstance;
    page.requestLogout();
    page.cancelLogout();

    expect(page.logoutModalOpen()).toBeFalse();
    expect(session.end).not.toHaveBeenCalled();
  });
});
