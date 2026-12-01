import { TestBed } from '@angular/core/testing';
import type { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { Router } from '@angular/router';
import { AuthSessionService } from '../auth/auth-session.service';
import type { AuthUser } from '../auth/auth-user';
import { changeLogsGuard } from './change-logs.guard';
import { MenuAccessService } from './menu-access.service';

describe('changeLogsGuard', () => {
  const run = (): unknown =>
    TestBed.runInInjectionContext(() => changeLogsGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));
  const text = (result: unknown): string => (result as { toString(): string }).toString();
  const user = (perfil: AuthUser['perfil']): AuthUser =>
    ({ codigo: 1, username: 'Fulano', displayName: 'Fulano', perfil });

  beforeEach(() => sessionStorage.clear());
  afterEach(() => sessionStorage.clear());

  it('libera o administrador que validou a senha do caixa', () => {
    TestBed.inject(AuthSessionService).start(user(3), false, '1234');
    TestBed.inject(MenuAccessService).unlock();

    expect(run()).toBeTrue();
  });

  it('consome a liberação: um segundo acesso exige a senha do caixa de novo', () => {
    const router = TestBed.inject(Router);
    TestBed.inject(AuthSessionService).start(user(3), false, '1234');
    TestBed.inject(MenuAccessService).unlock();

    expect(run()).toBeTrue();
    expect(text(run())).toBe(text(router.createUrlTree(['/menu'])));
  });

  it('devolve o administrador sem a senha do caixa validada para o Menu', () => {
    TestBed.inject(AuthSessionService).start(user(3), false, '1234');

    expect(text(run())).toBe(text(TestBed.inject(Router).createUrlTree(['/menu'])));
  });

  it('devolve os demais perfis e a sessão vazia para o Menu, mesmo com a senha do caixa liberada', () => {
    const router = TestBed.inject(Router);
    const access = TestBed.inject(MenuAccessService);
    access.unlock();
    expect(text(run())).toBe(text(router.createUrlTree(['/menu'])));

    for (const perfil of [1, 2] as const) {
      TestBed.inject(AuthSessionService).start(user(perfil), false, '1234');
      expect(text(run())).toBe(text(router.createUrlTree(['/menu'])));
    }
    // A liberação não foi gasta por quem não é administrador.
    expect(access.isUnlocked()).toBeTrue();
  });
});
