import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Observable } from 'rxjs';
import { timeout } from 'rxjs';
import { ApiConfigService } from '../config/api-config.service';
import type { LicenseStatus, TrialActivation } from './license-status';

@Injectable({ providedIn: 'root' })
export class LicenseApiService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ApiConfigService);

  status(): Observable<LicenseStatus> {
    return this.http.get<LicenseStatus>(`${this.config.baseUrl()}/api/licenca/status`).pipe(timeout(10000));
  }

  activateTrial(activation: TrialActivation): Observable<LicenseStatus> {
    return this.http.post<LicenseStatus>(`${this.config.baseUrl()}/api/licenca/ativar-teste`, activation)
      .pipe(timeout(30000));
  }

  /** Confirma a licença agora no servidor de licenças (depois de um pagamento ou desbloqueio). */
  sync(): Observable<LicenseStatus> {
    return this.http.post<LicenseStatus>(`${this.config.baseUrl()}/api/licenca/sincronizar`, {})
      .pipe(timeout(30000));
  }
}
