import { inject } from '@angular/core';
import type { CanActivateFn } from '@angular/router';
import { Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { LicenseApiService } from './license-api.service';

/**
 * Na entrada do app (login), confere a licença do servidor. Sem licença ativa, abre a tela de
 * licença. Se o servidor não responder, segue para o login, que já mostra o erro de conexão.
 */
export const licenseGuard: CanActivateFn = () => {
  const router = inject(Router);
  return inject(LicenseApiService).status().pipe(
    map((status) => status.ativa ? true : router.createUrlTree(['/licenca'])),
    catchError(() => of(true))
  );
};
