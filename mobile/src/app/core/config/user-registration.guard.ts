import { inject } from '@angular/core';
import type { CanActivateFn } from '@angular/router';
import { Router } from '@angular/router';
import { AuthSessionService } from '../auth/auth-session.service';
import { SettingsAccessService } from './settings-access.service';

const ADMINISTRATOR_PROFILE = 3;

export const userRegistrationGuard: CanActivateFn = () => {
  const router = inject(Router);
  if (inject(AuthSessionService).user()?.perfil !== ADMINISTRATOR_PROFILE) {
    return router.createUrlTree(['/home']);
  }

  return inject(SettingsAccessService).consume()
    ? true
    : router.createUrlTree(['/home']);
};
