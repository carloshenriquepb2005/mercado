import { TestBed } from '@angular/core/testing';
import type { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree } from '@angular/router';
import { Router } from '@angular/router';
import { firstValueFrom, isObservable, of, throwError, type Observable } from 'rxjs';
import { LicenseApiService } from './license-api.service';
import type { LicenseStatus } from './license-status';
import { licenseGuard } from './license.guard';

describe('licenseGuard', () => {
  const api = jasmine.createSpyObj<LicenseApiService>('api', ['status']);
  const run = async (): Promise<boolean | UrlTree> => {
    const result = TestBed.runInInjectionContext(() =>
      licenseGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));
    return firstValueFrom(isObservable(result) ? result as Observable<boolean | UrlTree> : of(result as boolean));
  };
  const status = (ativa: boolean): LicenseStatus => ({
    situacao: ativa ? 'ATIVA' : 'EXPIRADA', ativa, tipo: 'TESTE', cnpj: null, expiraEm: null,
    diasRestantes: 0, validoAte: null, mensagem: ''
  });

  beforeEach(() => TestBed.configureTestingModule({ providers: [{ provide: LicenseApiService, useValue: api }] }));

  it('libera com a licença ativa', async () => {
    api.status.and.returnValue(of(status(true)));
    expect(await run()).toBeTrue();
  });

  it('leva para a tela de licença quando ela não está ativa', async () => {
    api.status.and.returnValue(of(status(false)));
    expect((await run()).toString()).toBe(TestBed.inject(Router).createUrlTree(['/licenca']).toString());
  });

  it('segue para o login quando o servidor não responde', async () => {
    api.status.and.returnValue(throwError(() => new Error('offline')));
    expect(await run()).toBeTrue();
  });
});
