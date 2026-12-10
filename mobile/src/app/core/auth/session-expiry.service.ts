import { inject, Injectable } from '@angular/core';
import { Router } from '@angular/router';
import { NotificationService } from '../feedback/notification.service';
import { AuthSessionService } from './auth-session.service';

export const SESSION_EXPIRED_MESSAGE = 'Sua sessão expirou ou sua senha foi alterada. Entre novamente.';

/** Encerra a sessão cujas credenciais deixaram de valer e leva o usuário de volta ao login. */
@Injectable({ providedIn: 'root' })
export class SessionExpiryService {
  private readonly session = inject(AuthSessionService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);

  expire(): void {
    // Várias requisições podem falhar juntas: só a primeira avisa e navega.
    if (!this.session.isAuthenticated()) return;
    this.session.end();
    void this.notifications.show(SESSION_EXPIRED_MESSAGE, { duration: 3600 });
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }
}
