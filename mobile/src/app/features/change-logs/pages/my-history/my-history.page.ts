import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { IonContent } from '@ionic/angular/standalone';
import { finalize } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { ChangeLogApiService } from '../../data-access/change-log-api.service';
import type { AcaoLog, PaginaLogs } from '../../models/change-log';
import { groupLogsByOperation } from '../../utils/change-log-group.util';
import type { LogGroup } from '../../utils/change-log-group.util';
import {
  ACTION_LABELS, formatLogDateTime, formatLogField, formatLogValue
} from '../../utils/change-log-format.util';

const PAGE_SIZE = 20;

@Component({
  selector: 'app-my-history-page',
  standalone: true,
  imports: [IonContent, AppHeaderComponent],
  templateUrl: './my-history.page.html',
  styleUrl: './my-history.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class MyHistoryPage implements OnInit {
  private readonly api = inject(ChangeLogApiService);
  private readonly session = inject(AuthSessionService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);

  readonly groups = signal<LogGroup[]>([]);
  readonly lastPage = signal<PaginaLogs | null>(null);
  readonly loading = signal(false);
  readonly errorMessage = signal('');
  /** Existe outra página depois da última carregada. */
  readonly hasMore = computed(() => {
    const page = this.lastPage();
    return page !== null && page.pagina < page.totalPaginas - 1;
  });

  readonly formatDateTime = formatLogDateTime;
  readonly formatField = formatLogField;
  readonly formatValue = formatLogValue;

  ngOnInit(): void {
    this.loadNext();
  }

  /** Carrega a primeira página ou a seguinte à última carregada (também serve para tentar novamente). */
  loadNext(): void {
    if (this.loading()) return;
    const credentials = this.session.userCredentials();
    if (!credentials) {
      this.requireNewLogin();
      return;
    }

    const last = this.lastPage();
    this.loading.set(true);
    this.errorMessage.set('');
    this.api.meuHistorico(credentials, last ? last.pagina + 1 : 0, PAGE_SIZE).pipe(
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: (page) => {
        this.groups.update((current) => groupLogsByOperation(page.itens, current));
        this.lastPage.set(page);
      },
      error: (error: unknown) => this.errorMessage.set(this.messageFor(error))
    });
  }

  actionLabel(action: AcaoLog): string {
    return ACTION_LABELS[action];
  }

  requireNewLogin(): void {
    this.session.end();
    void this.notifications.show('Entre novamente para ver seu histórico.', { duration: 3200 });
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }

  private messageFor(error: unknown): string {
    if (!(error instanceof AppError)) return 'Não foi possível carregar seu histórico.';
    return error.status === 401
      ? 'Não foi possível validar seu usuário. Entre novamente para continuar.'
      : error.userMessage;
  }
}
