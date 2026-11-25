import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, throwError } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { UserApiService } from '../../data-access/user-api.service';
import { UserRegistrationPage } from './user-registration.page';

describe('UserRegistrationPage', () => {
  const api = jasmine.createSpyObj<UserApiService>('api', ['listarPerfis', 'cadastrar']);
  const session = jasmine.createSpyObj<AuthSessionService>('session', ['adminCredentials', 'end']);
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);
  const notifications = jasmine.createSpyObj<NotificationService>('notifications', ['show']);
  const credentials = { username: 'Admin', password: 'segredo' };
  const profiles = [{ id: 1, descricao: 'Usuário' }, { id: 3, descricao: 'Administrador' }];

  function createPage(): UserRegistrationPage {
    const page = TestBed.createComponent(UserRegistrationPage).componentInstance;
    page.ngOnInit();
    return page;
  }

  beforeEach(() => {
    api.listarPerfis.and.returnValue(of(profiles));
    api.cadastrar.and.returnValue(of({ codigo: 60, nome: 'Maria', perfil: 1 }));
    session.adminCredentials.and.returnValue(credentials);
    router.navigateByUrl.and.resolveTo(true);
    notifications.show.and.resolveTo();
    TestBed.configureTestingModule({
      imports: [UserRegistrationPage],
      providers: [provideIonicAngular(),
        { provide: UserApiService, useValue: api },
        { provide: AuthSessionService, useValue: session },
        { provide: Router, useValue: router },
        { provide: NotificationService, useValue: notifications }]
    });
  });

  afterEach(() => {
    for (const spy of [api.listarPerfis, api.cadastrar, session.adminCredentials, session.end,
      router.navigateByUrl, notifications.show]) {
      spy.calls.reset();
    }
  });

  it('carrega os perfis de acesso ao abrir', () => {
    const page = createPage();
    expect(api.listarPerfis).toHaveBeenCalled();
    expect(page.profiles()).toEqual(profiles);
    expect(page.loadingProfiles()).toBeFalse();
  });

  it('exige novo login quando a senha do administrador não está em memória', () => {
    session.adminCredentials.and.returnValue(null);
    createPage();
    expect(api.listarPerfis).not.toHaveBeenCalled();
    expect(session.end).toHaveBeenCalled();
    expect(notifications.show).toHaveBeenCalledWith('Entre novamente para cadastrar usuários.', { duration: 3200 });
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });
  });

  it('cadastra com as credenciais do administrador, limpa o formulário e avisa o sucesso', () => {
    const page = createPage();
    page.form.setValue({ nome: '  Maria ', senha: '1234', perfil: 1 });
    page.togglePassword();
    page.save();

    expect(api.cadastrar).toHaveBeenCalledWith({
      nome: 'Maria', senha: '1234', perfil: 1, administrador: credentials
    });
    expect(page.form.getRawValue()).toEqual({ nome: '', senha: '', perfil: null });
    expect(page.showPassword()).toBeFalse();
    expect(page.saving()).toBeFalse();
    expect(notifications.show).toHaveBeenCalledWith('Usuário cadastrado com sucesso!', { color: 'success' });
  });

  it('não envia dados inválidos', () => {
    const page = createPage();
    page.save();
    expect(api.cadastrar).not.toHaveBeenCalled();
    expect(page.form.controls.nome.touched).toBeTrue();

    page.form.setValue({ nome: '1234567890123456', senha: '12345678901', perfil: 1 });
    expect(page.form.controls.nome.hasError('maxlength')).toBeTrue();
    expect(page.form.controls.senha.hasError('maxlength')).toBeTrue();

    page.form.setValue({ nome: 'Maria 😀', senha: '   ', perfil: 1 });
    expect(page.form.controls.nome.hasError('latin1')).toBeTrue();
    expect(page.form.controls.senha.hasError('blank')).toBeTrue();
    page.save();
    expect(api.cadastrar).not.toHaveBeenCalled();
  });

  it('não envia novamente enquanto salva', () => {
    const page = createPage();
    page.form.setValue({ nome: 'Maria', senha: '1234', perfil: 1 });
    page.saving.set(true);
    page.save();
    expect(api.cadastrar).not.toHaveBeenCalled();
  });

  it('exige novo login se a senha sumir da memória antes de salvar', () => {
    const page = createPage();
    page.form.setValue({ nome: 'Maria', senha: '1234', perfil: 1 });
    session.adminCredentials.and.returnValue(null);
    page.save();
    expect(api.cadastrar).not.toHaveBeenCalled();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });
  });

  it('mostra mensagens por status e mantém o formulário preenchido', () => {
    const page = createPage();
    page.form.setValue({ nome: 'Maria', senha: '1234', perfil: 1 });
    const cases: [number, string][] = [
      [400, 'Confira o nome (até 15 caracteres), a senha (até 10) e o perfil informados.'],
      [401, 'Não foi possível validar o administrador. Entre novamente para continuar.'],
      [403, 'Você não tem permissão para cadastrar usuários.'],
      [409, 'Já existe um usuário com este nome.'],
      [503, 'Servidor ou banco de dados indisponível.']
    ];
    for (const [status, message] of cases) {
      api.cadastrar.and.returnValue(throwError(() => new AppError(status, 'Servidor ou banco de dados indisponível.')));
      page.save();
      expect(page.errorMessage()).toBe(message);
      expect(page.form.controls.nome.value).toBe('Maria');
    }

    api.cadastrar.and.returnValue(throwError(() => new Error('falha')));
    page.save();
    expect(page.errorMessage()).toBe('Não foi possível cadastrar o usuário.');
    expect(notifications.show).not.toHaveBeenCalled();
  });

  it('permite tentar novamente quando os perfis não carregam', () => {
    api.listarPerfis.and.returnValue(throwError(() => new AppError(503, 'Servidor ou banco de dados indisponível.')));
    const page = createPage();
    expect(page.profilesError()).toBe('Servidor ou banco de dados indisponível.');

    api.listarPerfis.and.returnValue(throwError(() => new Error('falha')));
    page.loadProfiles();
    expect(page.profilesError()).toBe('Não foi possível carregar os perfis.');

    api.listarPerfis.and.returnValue(of(profiles));
    page.loadProfiles();
    expect(page.profilesError()).toBe('');
    expect(page.profiles()).toEqual(profiles);
  });

  it('alterna a visibilidade da senha', () => {
    const page = createPage();
    page.togglePassword();
    expect(page.showPassword()).toBeTrue();
  });
});
