import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { NotificationService } from '../feedback/notification.service';
import { AuthSessionService } from './auth-session.service';
import { SESSION_EXPIRED_MESSAGE, SessionExpiryService } from './session-expiry.service';

describe('SessionExpiryService', () => {
  const session = jasmine.createSpyObj<AuthSessionService>('session', ['isAuthenticated', 'end']);
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);
  const notifications = jasmine.createSpyObj<NotificationService>('notifications', ['show']);
  let service: SessionExpiryService;

  beforeEach(() => {
    for (const spy of [session.isAuthenticated, session.end, router.navigateByUrl, notifications.show]) spy.calls.reset();
    router.navigateByUrl.and.resolveTo(true);
    notifications.show.and.resolveTo();
    TestBed.configureTestingModule({
      providers: [{ provide: AuthSessionService, useValue: session }, { provide: Router, useValue: router },
        { provide: NotificationService, useValue: notifications }]
    });
    service = TestBed.inject(SessionExpiryService);
  });

  it('encerra a sessão, avisa e volta ao login', () => {
    session.isAuthenticated.and.returnValue(true);
    service.expire();

    expect(session.end).toHaveBeenCalledTimes(1);
    expect(notifications.show).toHaveBeenCalledOnceWith(SESSION_EXPIRED_MESSAGE, { duration: 3600 });
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith('/login', { replaceUrl: true });
  });

  it('não repete o aviso quando várias requisições falham juntas', () => {
    session.isAuthenticated.and.returnValue(false);
    service.expire();

    expect(session.end).not.toHaveBeenCalled();
    expect(notifications.show).not.toHaveBeenCalled();
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });
});
