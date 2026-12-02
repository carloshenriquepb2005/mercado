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
import type { AcaoLog, PaginaLogs } from '../../models/change-log';
import { groupLogsByOperation } from '../../utils/change-log-group.util';
import type { LogGroup } from '../../utils/change-log-group.util';
import {
  ACTION_LABELS, formatLogDateTime, formatLogField, formatLogValue
} from '../../utils/change-log-format.util';
import { CURRENT_DATE, defaultLogFilters, hasActiveFilters } from '../../utils/change-log-period.util';
import type { LogFilters } from '../../utils/change-log-period.util';

const PAGE_SIZE = 20;

@Component({
  selector: 'app-my-history-page',
  standalone: true,
  imports: [IonContent, AppHeaderComponent, LogFiltersComponent],
  templateUrl: './my-history.page.html',
  styleUrl: './my-history.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class MyHistoryPage implements OnInit {
  private readonly api = inject(ChangeLogApiService);
  private readonly session = inject(AuthSessionService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly currentDate = inject(CURRENT_DATE);
  private requestSubscription: Subscription | null = null;

  /** Filtros aplicados; ao abrir, o período padrão é o mês atual (os mesmos da tela de logs). */
  readonly filters = signal<LogFilters>(defaultLogFilters(this.currentDate()));
  readonly groups = signal<LogGroup[]>([]);
  readonly lastPage = signal<PaginaLogs | null>(null);
  readonly loading = signal(false);
  readonly errorMessage = signal('');
  /** Existe outra página depois da última carregada. */
  readonly hasMore = computed(() => {
    const page = this.lastPage();
    return page !== null && page.pagina < page.totalPaginas - 1;
  });
  /** Sem registros: diferencia "nunca alterou nada" de "nada encontrado com estes filtros". */
  readonly emptyMessage = computed(() => hasActiveFilters(this.filters())
    ? 'Nenhuma alteração encontrada para os filtros escolhidos.'
    : 'Você ainda não fez alterações.');

  readonly formatDateTime = formatLogDateTime;
  readonly formatField = formatLogField;
  readonly formatValue = formatLogValue;

  ngOnInit(): void {
    this.fetch(0);
  }

  /** Filtro novo recomeça a lista da primeira página, descartando uma consulta em andamento. */
  onFiltersChange(filters: LogFilters): void {
    this.filters.set(filters);
    this.groups.set([]);
    this.lastPage.set(null);
    this.fetch(0);
  }

  /** Carrega a página seguinte à última carregada; sem página carregada, tenta a primeira de novo. */
  loadNext(): void {
    if (this.loading()) return;
    const last = this.lastPage();
    this.fetch(last ? last.pagina + 1 : 0);
  }

  actionLabel(action: AcaoLog): string {
    return ACTION_LABELS[action];
  }

  requireNewLogin(): void {
    this.session.end();
    void this.notifications.show('Entre novamente para ver seu histórico.', { duration: 3200 });
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }

  private fetch(pageIndex: number): void {
    const credentials = this.session.userCredentials();
    if (!credentials) {
      this.requireNewLogin();
      return;
    }

    const { busca, acao, period } = this.filters();
    this.requestSubscription?.unsubscribe();
    this.loading.set(true);
    this.errorMessage.set('');
    this.requestSubscription = this.api.meuHistorico(credentials, {
      busca, ...period, ...(acao ? { acao } : {}), pagina: pageIndex, tamanho: PAGE_SIZE
    }).pipe(
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: (page) => {
        this.groups.update((current) => groupLogsByOperation(page.itens, current));
        this.lastPage.set(page);
      },
      error: (error: unknown) => this.errorMessage.set(this.messageFor(error))
    });
  }

  private messageFor(error: unknown): string {
    if (!(error instanceof AppError)) return 'Não foi possível carregar seu histórico.';
    return error.status === 401
      ? 'Não foi possível validar seu usuário. Entre novamente para continuar.'
      : error.userMessage;
  }
}
