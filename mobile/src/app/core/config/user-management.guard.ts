import { inject } from '@angular/core';
import type { CanActivateFn } from '@angular/router';
import { Router } from '@angular/router';
import { AuthSessionService } from '../auth/auth-session.service';
import { MenuAccessService } from './menu-access.service';

const ADMINISTRATOR_PROFILE = 3;

export const userManagementGuard: CanActivateFn = () => {
  const router = inject(Router);
  if (inject(AuthSessionService).user()?.perfil !== ADMINISTRATOR_PROFILE) {
    return router.createUrlTree(['/home']);
  }

  return inject(MenuAccessService).consume()
    ? true
    : router.createUrlTree(['/home']);
};
