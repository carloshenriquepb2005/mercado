import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { IonContent } from '@ionic/angular/standalone';
import { finalize } from 'rxjs';
import type { Subscription } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { LogFiltersComponent } from '../../components/log-filters/log-filters.component';
import { ChangeLogApiService } from '../../data-access/change-log-api.service';
import type { AcaoLog, LogAlteracao, PaginaLogs } from '../../models/change-log';
import {
  ACTION_LABELS, formatLogDateTime, formatLogField, formatLogValue
} from '../../utils/change-log-format.util';
import { CURRENT_DATE, defaultLogFilters } from '../../utils/change-log-period.util';
import type { LogFilters } from '../../utils/change-log-period.util';

const PAGE_SIZE = 20;

@Component({
  selector: 'app-change-logs-page',
  standalone: true,
  imports: [IonContent, AppHeaderComponent, LogFiltersComponent],
  templateUrl: './change-logs.page.html',
  styleUrl: './change-logs.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ChangeLogsPage implements OnInit {
  private readonly api = inject(ChangeLogApiService);
  private readonly session = inject(AuthSessionService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly currentDate = inject(CURRENT_DATE);
  private requestSubscription: Subscription | null = null;

  /** Filtros aplicados; ao abrir, o período padrão é o mês atual. */
  readonly filters = signal<LogFilters>(defaultLogFilters(this.currentDate()));

  readonly result = signal<PaginaLogs | null>(null);
  readonly loading = signal(false);
  readonly errorMessage = signal('');
  readonly items = computed<LogAlteracao[]>(() => this.result()?.itens ?? []);
  readonly currentPage = computed(() => this.result()?.pagina ?? 0);
  readonly totalPages = computed(() => this.result()?.totalPaginas ?? 0);
  readonly summary = computed(() => {
    const result = this.result();
    if (!result || result.totalElementos === 0) return '';
    const first = result.pagina * result.tamanho + 1;
    const last = first + result.itens.length - 1;
    return `${first}–${last} de ${result.totalElementos}`;
  });

  readonly formatDateTime = formatLogDateTime;
  readonly formatField = formatLogField;
  readonly formatValue = formatLogValue;

  ngOnInit(): void {
    this.load(0);
  }

  /** Qualquer mudança de filtro volta para a primeira página. */
  onFiltersChange(filters: LogFilters): void {
    this.filters.set(filters);
    this.load(0);
  }

  previousPage(): void {
    if (this.currentPage() > 0 && !this.loading()) this.load(this.currentPage() - 1);
  }

  nextPage(): void {
    if (this.currentPage() < this.totalPages() - 1 && !this.loading()) this.load(this.currentPage() + 1);
  }

  actionLabel(action: AcaoLog): string {
    return ACTION_LABELS[action];
  }

  load(pageIndex: number): void {
    const credentials = this.session.userCredentials();
    if (!credentials) {
      this.requireNewLogin();
      return;
    }

    const { busca, acao, period } = this.filters();
    // Uma consulta nova substitui a anterior: evita que uma resposta antiga sobrescreva a mais recente.
    this.requestSubscription?.unsubscribe();
    this.loading.set(true);
    this.errorMessage.set('');
    this.requestSubscription = this.api.consultar(credentials, {
      busca, ...period, ...(acao ? { acao } : {}), pagina: pageIndex, tamanho: PAGE_SIZE
    }).pipe(
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: (result) => this.result.set(result),
      error: (error: unknown) => this.errorMessage.set(this.messageFor(error))
    });
  }

  requireNewLogin(): void {
    this.session.end();
    void this.notifications.show('Entre novamente para ver os logs.', { duration: 3200 });
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }

  private messageFor(error: unknown): string {
    if (!(error instanceof AppError)) return 'Não foi possível carregar os logs.';
    switch (error.status) {
      case 401: return 'Não foi possível validar o administrador. Entre novamente para continuar.';
      case 403: return 'Você não tem permissão para ver os logs.';
      default: return error.userMessage;
    }
  }
}
