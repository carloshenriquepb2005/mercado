import { TestBed } from '@angular/core/testing';
import { AuthSessionService } from './auth-session.service';
import type { AuthUser } from './auth-user';

describe('AuthSessionService', () => {
  const admin: AuthUser = { codigo: 1, username: 'Admin', displayName: 'Admin', perfil: 3 };

  beforeEach(() => {
    sessionStorage.clear();
    localStorage.clear();
  });

  afterEach(() => {
    sessionStorage.clear();
    localStorage.clear();
  });

  it('guarda a senha somente em memória e nunca em storage', () => {
    const session = TestBed.inject(AuthSessionService);
    session.start(admin, true, 'segredo');

    expect(session.adminCredentials()).toEqual({ username: 'Admin', password: 'segredo' });
    const stored = JSON.stringify({ ...sessionStorage }) + JSON.stringify({ ...localStorage });
    expect(stored).not.toContain('segredo');
  });

  it('limpa a senha ao encerrar a sessão', () => {
    const session = TestBed.inject(AuthSessionService);
    session.start(admin, false, 'segredo');
    session.end();

    expect(session.adminCredentials()).toBeNull();
    expect(session.isAuthenticated()).toBeFalse();
  });

  it('atualiza a senha em memória quando o administrador troca a própria senha', () => {
    const session = TestBed.inject(AuthSessionService);
    session.start(admin, false, 'segredo');
    session.updateAdminPassword('nova');

    expect(session.adminCredentials()).toEqual({ username: 'Admin', password: 'nova' });
    expect(JSON.stringify({ ...sessionStorage }) + JSON.stringify({ ...localStorage })).not.toContain('nova');
  });

  it('expõe as credenciais do usuário logado de qualquer perfil', () => {
    const session = TestBed.inject(AuthSessionService);
    session.start({ codigo: 7, username: 'Maria', displayName: 'Maria', perfil: 1 }, false, '1234');

    expect(session.userCredentials()).toEqual({ username: 'Maria', password: '1234' });
  });

  it('não expõe credenciais sem sessão iniciada', () => {
    expect(TestBed.inject(AuthSessionService).userCredentials()).toBeNull();
  });

  it('não guarda senha sem sessão iniciada', () => {
    const session = TestBed.inject(AuthSessionService);
    session.updateAdminPassword('nova');

    expect(session.adminCredentials()).toBeNull();
  });

  it('restaura o usuário sem a senha quando a página é recarregada', () => {
    TestBed.inject(AuthSessionService).start(admin, false, 'segredo');

    TestBed.resetTestingModule();
    const restored = TestBed.inject(AuthSessionService);

    expect(restored.isAuthenticated()).toBeTrue();
    expect(restored.user()?.perfil).toBe(3);
    expect(restored.adminCredentials()).toBeNull();
  });
});
