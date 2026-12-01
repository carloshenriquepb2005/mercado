import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { IonContent, IonIcon } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { closeOutline, funnelOutline, searchOutline } from 'ionicons/icons';
import { debounceTime, finalize, map } from 'rxjs';
import type { Subscription } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { ChangeLogApiService } from '../../data-access/change-log-api.service';
import type { AcaoLog, LogAlteracao, PaginaLogs } from '../../models/change-log';
import {
  ACTION_LABELS, formatLogDateTime, formatLogField, formatLogValue
} from '../../utils/change-log-format.util';
import { CURRENT_DATE, formatPeriod, monthPeriod, NO_PERIOD } from '../../utils/change-log-period.util';
import type { LogPeriod } from '../../utils/change-log-period.util';

const PAGE_SIZE = 20;
/** Tempo sem digitar antes de a busca ser aplicada sozinha. */
const SEARCH_DEBOUNCE_MS = 400;

@Component({
  selector: 'app-change-logs-page',
  standalone: true,
  imports: [ReactiveFormsModule, IonContent, IonIcon, AppHeaderComponent],
  templateUrl: './change-logs.page.html',
  styleUrl: './change-logs.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ChangeLogsPage implements OnInit {
  private readonly api = inject(ChangeLogApiService);
  private readonly session = inject(AuthSessionService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly currentDate = inject(CURRENT_DATE);
  private requestSubscription: Subscription | null = null;
  /** Última busca enviada à API: evita repetir a consulta quando a busca digitada não mudou. */
  private lastSearch = '';

  readonly actionOptions: ReadonlyArray<{ value: '' | AcaoLog; label: string }> = [
    { value: '', label: 'Todas' },
    { value: 'ALTERACAO_PRECO_APP', label: ACTION_LABELS.ALTERACAO_PRECO_APP },
    { value: 'ENTRADA_ESTOQUE_APP', label: ACTION_LABELS.ENTRADA_ESTOQUE_APP }
  ];

  /** Barra de pesquisa única: usuário, código do produto ou descrição do produto. */
  readonly search = new FormControl('', { nonNullable: true });
  /** Rascunho dos filtros avançados, editado dentro do modal. */
  readonly advancedForm = new FormGroup({
    dataInicial: new FormControl('', { nonNullable: true }),
    horaInicial: new FormControl('', { nonNullable: true }),
    dataFinal: new FormControl('', { nonNullable: true }),
    horaFinal: new FormControl('', { nonNullable: true })
  });

  readonly action = signal<'' | AcaoLog>('');
  /**
   * Período já aplicado à lista (o rascunho do modal só vale depois de "Aplicar"). Ao abrir a tela, o padrão é o
   * mês atual, do primeiro ao último dia.
   */
  readonly advanced = signal<LogPeriod>(monthPeriod(this.currentDate()));
  readonly advancedOpen = signal(false);
  readonly advancedError = signal('');
  readonly advancedCount = computed(() => {
    const { dataInicial, dataFinal } = this.advanced();
    return (dataInicial ? 1 : 0) + (dataFinal ? 1 : 0);
  });
  /** Texto do período aplicado, mostrado sob os filtros rápidos para ficar claro o que está filtrado. */
  readonly periodLabel = computed(() => formatPeriod(this.advanced()));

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

  constructor() {
    addIcons({ closeOutline, funnelOutline, searchOutline });
    // A busca é aplicada sozinha pouco depois de parar de digitar; Enter aplica na hora.
    this.search.valueChanges.pipe(
      debounceTime(SEARCH_DEBOUNCE_MS),
      map((value) => value.trim()),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe((value) => {
      if (value !== this.lastSearch) this.load(0);
    });
  }

  ngOnInit(): void {
    this.load(0);
  }

  submitSearch(event?: Event): void {
    event?.preventDefault();
    this.load(0);
  }

  selectAction(value: '' | AcaoLog): void {
    if (this.action() === value) return;
    this.action.set(value);
    this.load(0);
  }

  openAdvanced(): void {
    this.advancedForm.setValue(this.advanced());
    this.advancedError.set('');
    this.advancedOpen.set(true);
  }

  closeAdvanced(): void {
    this.advancedOpen.set(false);
  }

  applyAdvanced(): void {
    const draft = this.advancedForm.getRawValue();
    const error = this.advancedErrorFor(draft);
    if (error) {
      this.advancedError.set(error);
      return;
    }
    this.advanced.set(draft);
    this.advancedOpen.set(false);
    this.load(0);
  }

  /** Preenche o rascunho com o mês atual; só vale depois de "Aplicar". */
  useCurrentMonth(): void {
    this.advancedForm.setValue(monthPeriod(this.currentDate()));
    this.advancedError.set('');
  }

  /** Remove o período: a lista passa a mostrar os registros de todas as datas. */
  clearAdvanced(): void {
    this.advancedForm.setValue(NO_PERIOD);
    this.advanced.set(NO_PERIOD);
    this.advancedError.set('');
    this.advancedOpen.set(false);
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

    const busca = this.search.value.trim();
    const action = this.action();
    const { dataInicial, horaInicial, dataFinal, horaFinal } = this.advanced();

    // Uma consulta nova substitui a anterior: evita que uma resposta antiga sobrescreva a mais recente.
    this.requestSubscription?.unsubscribe();
    this.lastSearch = busca;
    this.loading.set(true);
    this.errorMessage.set('');
    this.requestSubscription = this.api.consultar(credentials, {
      busca, dataInicial, horaInicial, dataFinal, horaFinal, ...(action ? { acao: action } : {}),
      pagina: pageIndex, tamanho: PAGE_SIZE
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

  /** Hora só vale com a data correspondente e o início não pode vir depois do fim. */
  private advancedErrorFor(filters: LogPeriod): string {
    if (filters.horaInicial && !filters.dataInicial) return 'Informe a data inicial junto com a hora inicial.';
    if (filters.horaFinal && !filters.dataFinal) return 'Informe a data final junto com a hora final.';
    if (filters.dataInicial && filters.dataFinal) {
      const start = `${filters.dataInicial}T${filters.horaInicial || '00:00'}`;
      const end = `${filters.dataFinal}T${filters.horaFinal || '23:59'}`;
      if (start > end) return 'O início do período não pode ser posterior ao fim.';
    }
    return '';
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
