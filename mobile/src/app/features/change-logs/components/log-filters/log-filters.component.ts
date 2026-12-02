import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, input, output, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { IonIcon } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { closeOutline, funnelOutline, searchOutline } from 'ionicons/icons';
import { debounceTime, map } from 'rxjs';
import type { AcaoLog } from '../../models/change-log';
import { ACTION_LABELS } from '../../utils/change-log-format.util';
import { CURRENT_DATE, formatPeriod, monthPeriod, NO_PERIOD } from '../../utils/change-log-period.util';
import type { LogFilters, LogPeriod } from '../../utils/change-log-period.util';

/** Tempo sem digitar antes de a busca ser aplicada sozinha. */
export const SEARCH_DEBOUNCE_MS = 400;

/**
 * Filtros das listas de logs, na ordem: barra de pesquisa, filtros rápidos de ação e botão de funil com o modal
 * de filtros avançados (período com data e hora). É controlado pela página: recebe os filtros aplicados em
 * `filters` e avisa cada mudança em `filtersChange`, sem consultar a API.
 */
@Component({
  selector: 'app-log-filters',
  standalone: true,
  imports: [ReactiveFormsModule, IonIcon],
  templateUrl: './log-filters.component.html',
  styleUrl: './log-filters.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class LogFiltersComponent implements OnInit {
  private readonly currentDate = inject(CURRENT_DATE);
  private readonly destroyRef = inject(DestroyRef);

  readonly filters = input.required<LogFilters>();
  readonly searchPlaceholder = input('Buscar por usuário, código ou produto');
  readonly filtersChange = output<LogFilters>();

  readonly actionOptions: ReadonlyArray<{ value: '' | AcaoLog; label: string }> = [
    { value: '', label: 'Todas' },
    { value: 'ALTERACAO_PRECO_APP', label: ACTION_LABELS.ALTERACAO_PRECO_APP },
    { value: 'ENTRADA_ESTOQUE_APP', label: ACTION_LABELS.ENTRADA_ESTOQUE_APP }
  ];

  readonly search = new FormControl('', { nonNullable: true });
  /** Rascunho do período, editado dentro do modal; só vale depois de "Aplicar". */
  readonly advancedForm = new FormGroup({
    dataInicial: new FormControl('', { nonNullable: true }),
    horaInicial: new FormControl('', { nonNullable: true }),
    dataFinal: new FormControl('', { nonNullable: true }),
    horaFinal: new FormControl('', { nonNullable: true })
  });

  readonly advancedOpen = signal(false);
  readonly advancedError = signal('');
  readonly advancedCount = computed(() => {
    const { dataInicial, dataFinal } = this.filters().period;
    return (dataInicial ? 1 : 0) + (dataFinal ? 1 : 0);
  });
  readonly periodLabel = computed(() => formatPeriod(this.filters().period));

  constructor() {
    addIcons({ closeOutline, funnelOutline, searchOutline });
    // A busca é aplicada sozinha pouco depois de parar de digitar; Enter aplica na hora.
    this.search.valueChanges.pipe(
      debounceTime(SEARCH_DEBOUNCE_MS),
      map((value) => value.trim()),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe((busca) => {
      if (busca !== this.filters().busca) this.emit({ busca });
    });
  }

  ngOnInit(): void {
    this.search.setValue(this.filters().busca, { emitEvent: false });
  }

  submitSearch(event?: Event): void {
    event?.preventDefault();
    this.emit({ busca: this.search.value.trim() });
  }

  selectAction(acao: '' | AcaoLog): void {
    if (this.filters().acao !== acao) this.emit({ acao });
  }

  openAdvanced(): void {
    this.advancedForm.setValue(this.filters().period);
    this.advancedError.set('');
    this.advancedOpen.set(true);
  }

  closeAdvanced(): void {
    this.advancedOpen.set(false);
  }

  /** Preenche o rascunho com o mês atual; só vale depois de "Aplicar". */
  useCurrentMonth(): void {
    this.advancedForm.setValue(monthPeriod(this.currentDate()));
    this.advancedError.set('');
  }

  applyAdvanced(): void {
    const period = this.advancedForm.getRawValue();
    const error = periodError(period);
    if (error) {
      this.advancedError.set(error);
      return;
    }
    this.advancedOpen.set(false);
    this.emit({ period });
  }

  /** Remove o período: a lista passa a mostrar registros de todas as datas. */
  clearAdvanced(): void {
    this.advancedForm.setValue(NO_PERIOD);
    this.advancedError.set('');
    this.advancedOpen.set(false);
    this.emit({ period: NO_PERIOD });
  }

  private emit(change: Partial<LogFilters>): void {
    this.filtersChange.emit({ ...this.filters(), ...change });
  }
}

/** Hora só vale com a data correspondente e o início não pode vir depois do fim (mesmas regras da API). */
function periodError(period: LogPeriod): string {
  if (period.horaInicial && !period.dataInicial) return 'Informe a data inicial junto com a hora inicial.';
  if (period.horaFinal && !period.dataFinal) return 'Informe a data final junto com a hora final.';
  if (period.dataInicial && period.dataFinal) {
    const start = `${period.dataInicial}T${period.horaInicial || '00:00'}`;
    const end = `${period.dataFinal}T${period.horaFinal || '23:59'}`;
    if (start > end) return 'O início do período não pode ser posterior ao fim.';
  }
  return '';
}
