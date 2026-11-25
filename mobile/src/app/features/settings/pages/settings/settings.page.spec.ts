import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { SettingsPage } from './settings.page';

describe('SettingsPage', () => {
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);

  beforeEach(() => {
    router.navigateByUrl.and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [SettingsPage],
      providers: [provideIonicAngular(), { provide: Router, useValue: router }]
    });
  });

  afterEach(() => router.navigateByUrl.calls.reset());

  it('pede a senha do caixa e abre a configuração do servidor quando confirmada', () => {
    const page = TestBed.createComponent(SettingsPage).componentInstance;
    page.openServerConfiguration();
    expect(page.modalOpen()).toBeTrue();

    page.confirmAccess();
    expect(page.modalOpen()).toBeFalse();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/configuracao-servidor');
  });

  it('permite fechar o diálogo sem navegar', () => {
    const page = TestBed.createComponent(SettingsPage).componentInstance;
    page.openServerConfiguration();
    page.closeModal();
    expect(page.modalOpen()).toBeFalse();
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('não oferece o cadastro de usuário em Ajustes', () => {
    const page = TestBed.createComponent(SettingsPage).componentInstance;
    expect('openUserRegistration' in page).toBeFalse();
  });
});
