import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Platform, provideIonicAngular } from '@ionic/angular/standalone';
import { of } from 'rxjs';
import type { Subscription } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { ConnectivityService } from '../../../../core/connectivity/connectivity.service';
import { SettingsAccessService } from '../../../../core/config/settings-access.service';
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

  it('exibe o card ativo Entrada no Estoque', () => {
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();

    const links = Array.from(fixture.nativeElement.querySelectorAll('a')) as HTMLAnchorElement[];
    const entryLink = links.find((link) => link.textContent?.includes('Entrada no Estoque'));

    expect(entryLink?.getAttribute('href')).toBe('/scanner/entrada');
    expect(entryLink?.classList).toContain('compact');
  });

  it('não exibe os cards Promoções e Inventário nem o botão Etiquetas', () => {
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    const grid = element.querySelector('.bento-grid') as HTMLElement;
    expect(grid.textContent).not.toContain('Promoções');
    expect(grid.textContent).not.toContain('Inventário');
    expect(grid.textContent).not.toContain('Em breve');
    expect(grid.querySelectorAll('app-home-action-card').length).toBe(3);

    const navigation = element.querySelector('.bottom-navigation') as HTMLElement;
    expect(navigation.textContent).not.toContain('Etiquetas');
    expect(navigation.querySelectorAll('button').length).toBe(3);
  });

  it('não exibe o card de configurações nem o de usuários para perfis diferentes de 3', () => {
    for (const perfil of [1, 2]) {
      session.user.set({ displayName: 'Atendente', perfil });
      const fixture = TestBed.createComponent(HomePage);
      fixture.detectChanges();

      const text = (fixture.nativeElement.querySelector('.bento-grid') as HTMLElement).textContent as string;
      expect(text).not.toContain('Usuários');
      expect(text).not.toContain('Configurações');
      expect(fixture.componentInstance.isAdministrator()).toBeFalse();
    }
  });

  it('exibe o card Usuários (cadastro e edição) no lugar de Configurações para o perfil 3 e pede a senha do caixa', () => {
    session.user.set(administrator);
    const fixture = TestBed.createComponent(HomePage);
    fixture.detectChanges();

    const grid = fixture.nativeElement.querySelector('.bento-grid') as HTMLElement;
    expect(grid.textContent).toContain('Usuários');
    expect(grid.textContent).toContain('Cadastrar e editar');
    expect(grid.textContent).not.toContain('Configurações');
    expect(fixture.nativeElement.querySelector('app-cashier-password-modal')).toBeNull();

    const card = Array.from(grid.querySelectorAll('button'))
      .find((button) => button.textContent?.includes('Usuários')) as HTMLButtonElement;
    card.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.userManagementModalOpen()).toBeTrue();
    expect(fixture.nativeElement.querySelector('app-cashier-password-modal')).not.toBeNull();
  });

  it('abre a tela de usuários somente depois da senha do caixa', () => {
    const navigate = spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    session.user.set(administrator);
    const page = TestBed.createComponent(HomePage).componentInstance;
    page.openUserManagement();
    expect(navigate).not.toHaveBeenCalled();

    page.confirmUserManagementAccess();
    expect(page.userManagementModalOpen()).toBeFalse();
    expect(navigate).toHaveBeenCalledWith('/usuarios');
  });

  it('ignora o pedido de gestão de usuários para quem não é administrador', () => {
    const page = TestBed.createComponent(HomePage).componentInstance;
    page.openUserManagement();
    expect(page.userManagementModalOpen()).toBeFalse();
  });

  it('fecha o diálogo da senha do caixa com o botão voltar e ao sair da página', () => {
    session.user.set(administrator);
    const page = TestBed.createComponent(HomePage).componentInstance;
    page.ionViewDidEnter();
    const handleBackButton = backButton.subscribeWithPriority.calls.mostRecent().args[1];

    page.openUserManagement();
    handleBackButton(() => undefined);
    expect(page.userManagementModalOpen()).toBeFalse();
    expect(page.logoutModalOpen()).toBeFalse();

    page.openUserManagement();
    page.ionViewWillLeave();
    expect(page.userManagementModalOpen()).toBeFalse();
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
