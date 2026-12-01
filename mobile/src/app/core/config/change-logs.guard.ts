import { inject } from '@angular/core';
import type { CanActivateFn } from '@angular/router';
import { Router } from '@angular/router';
import { AuthSessionService } from '../auth/auth-session.service';
import { MenuAccessService } from './menu-access.service';

const ADMINISTRATOR_PROFILE = 3;

/**
 * Os logs de alterações são exclusivos do administrador (perfil 3) e exigem a senha do caixa,
 * validada no Menu e de uso único. Sem uma das duas condições, o usuário volta para o Menu.
 */
export const changeLogsGuard: CanActivateFn = () => {
  const router = inject(Router);
  if (inject(AuthSessionService).user()?.perfil !== ADMINISTRATOR_PROFILE) {
    return router.createUrlTree(['/menu']);
  }

  return inject(MenuAccessService).consume()
    ? true
    : router.createUrlTree(['/menu']);
};
