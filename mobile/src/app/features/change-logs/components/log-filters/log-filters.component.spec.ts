import type { ComponentFixture } from '@angular/core/testing';
import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { CURRENT_DATE, NO_PERIOD } from '../../utils/change-log-period.util';
import type { LogFilters } from '../../utils/change-log-period.util';
import { LogFiltersComponent } from './log-filters.component';

describe('LogFiltersComponent', () => {
  const NOVEMBER = { dataInicial: '2026-11-01', horaInicial: '', dataFinal: '2026-11-30', horaFinal: '' };
  const DEFAULT_FILTERS: LogFilters = { busca: '', acao: '', period: NOVEMBER };

  let fixture: ComponentFixture<LogFiltersComponent>;
  let component: LogFiltersComponent;
  let emitted: LogFilters[];

  /** Simula a página: recebe o evento e devolve os filtros aplicados ao componente (componente controlado). */
  const create = (filters: LogFilters = DEFAULT_FILTERS, placeholder?: string): void => {
    fixture = TestBed.createComponent(LogFiltersComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('filters', filters);
    if (placeholder) fixture.componentRef.setInput('searchPlaceholder', placeholder);
    emitted = [];
    component.filtersChange.subscribe((value) => {
      emitted.push(value);
      fixture.componentRef.setInput('filters', value);
    });
    fixture.detectChanges();
  };
  const element = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const chips = (): HTMLButtonElement[] => Array.from(element().querySelectorAll<HTMLButtonElement>('.filter-chip'));

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [LogFiltersComponent],
      providers: [provideIonicAngular(), { provide: CURRENT_DATE, useValue: () => new Date(2026, 10, 15, 12) }]
    });
  });

  describe('layout', () => {
    it('mostra, nesta ordem, a barra de pesquisa e a linha com os filtros rápidos e o funil', () => {
      create();

      const blocks = Array.from(element().children).map((child) => child.className.split(' ')[0]);
      expect(blocks.slice(0, 2)).toEqual(['search-bar', 'quick-row']);
      const quickRow = element().querySelector('.quick-row')!;
      expect(Array.from(quickRow.children).map((child) => child.className.split(' ')[0]))
        .toEqual(['chips', 'advanced-button']);
      expect(chips().map((chip) => chip.textContent?.trim()))
        .toEqual(['Todas', 'Alteração de preço', 'Entrada no estoque']);
      expect(element().querySelector('.advanced-button ion-icon')?.getAttribute('name')).toBe('funnel-outline');
    });

    it('tem um único campo de texto, sem combobox, e o modal começa fechado', () => {
      create();

      expect(element().querySelectorAll('input').length).toBe(1);
      expect(element().querySelector('input#log-search')).not.toBeNull();
      expect(element().querySelector('select')).toBeNull();
      expect(element().querySelector('.modal-backdrop')).toBeNull();
    });

    it('usa o texto de ajuda informado na barra de pesquisa', () => {
      create(DEFAULT_FILTERS, 'Buscar por código ou produto');

      const input = element().querySelector('input#log-search') as HTMLInputElement;
      expect(input.placeholder).toBe('Buscar por código ou produto');
      expect(input.getAttribute('aria-label')).toBe('Buscar por código ou produto');
    });

    it('começa com a busca já aplicada no campo', () => {
      create({ ...DEFAULT_FILTERS, busca: 'refri' });

      expect(component.search.value).toBe('refri');
    });

    it('mostra o período aplicado e a quantidade de datas ativas no funil', () => {
      create();

      expect(element().querySelector('.period')?.textContent).toContain('01/11/2026 a 30/11/2026');
      expect(element().querySelector('.advanced-button .badge')?.textContent?.trim()).toBe('2');
      expect(element().querySelector('.advanced-button')?.classList).toContain('active');
    });

    it('sem período, não mostra o período nem a bolinha do funil', () => {
      create({ ...DEFAULT_FILTERS, period: NO_PERIOD });

      expect(element().querySelector('.period')).toBeNull();
      expect(element().querySelector('.advanced-button .badge')).toBeNull();
      expect(element().querySelector('.advanced-button')?.classList).not.toContain('active');
    });
  });

  describe('filtros rápidos', () => {
    it('emite a ação tocada, mantendo busca e período, e marca o filtro ativo', () => {
      create({ ...DEFAULT_FILTERS, busca: 'refri' });

      chips()[2].click();
      fixture.detectChanges();

      expect(emitted).toEqual([{ busca: 'refri', acao: 'ENTRADA_ESTOQUE_APP', period: NOVEMBER }]);
      expect(chips()[2].getAttribute('aria-pressed')).toBe('true');
      expect(chips()[0].getAttribute('aria-pressed')).toBe('false');

      chips()[0].click();
      expect(emitted[1].acao).toBe('');
    });

    it('não emite ao tocar no filtro que já está selecionado', () => {
      create();

      chips()[0].click();

      expect(emitted).toEqual([]);
    });
  });

  describe('barra de pesquisa', () => {
    it('emite a busca sem espaços nas pontas depois de parar de digitar', fakeAsync(() => {
      create();
      component.search.setValue('  maria 789 ');

      tick(399);
      expect(emitted).toEqual([]);
      tick(1);

      expect(emitted).toEqual([{ ...DEFAULT_FILTERS, busca: 'maria 789' }]);
    }));

    it('junta digitações rápidas em uma só busca e ignora mudança que não altera o texto', fakeAsync(() => {
      create();
      component.search.setValue('m');
      tick(200);
      component.search.setValue('ma');
      tick(200);
      component.search.setValue('mar');
      tick(400);
      expect(emitted.map((value) => value.busca)).toEqual(['mar']);

      component.search.setValue('mar  ');
      tick(400);
      expect(emitted.length).toBe(1);
    }));

    it('aplica na hora com Enter, sem repetir quando o tempo de espera termina', fakeAsync(() => {
      create();
      component.search.setValue('789');

      const form = element().querySelector('form.search-bar') as HTMLFormElement;
      const submit = new Event('submit', { cancelable: true });
      form.dispatchEvent(submit);

      expect(submit.defaultPrevented).toBeTrue();
      expect(emitted.map((value) => value.busca)).toEqual(['789']);
      tick(400);
      expect(emitted.length).toBe(1);
    }));
  });

  describe('modal de filtros avançados', () => {
    const openModal = (): HTMLElement => {
      (element().querySelector('.advanced-button') as HTMLButtonElement).click();
      fixture.detectChanges();
      return element().querySelector('[role="dialog"]') as HTMLElement;
    };

    it('abre pelo funil com data e hora de início e de fim, preenchidas com o período aplicado', () => {
      create();

      const dialog = openModal();

      expect(component.advancedOpen()).toBeTrue();
      expect(dialog.textContent).toContain('Filtros avançados');
      expect(dialog.querySelector('input[type="date"]#advanced-start-date')).not.toBeNull();
      expect(dialog.querySelector('input[type="time"]#advanced-start-time')).not.toBeNull();
      expect(dialog.querySelector('input[type="date"]#advanced-end-date')).not.toBeNull();
      expect(dialog.querySelector('input[type="time"]#advanced-end-time')).not.toBeNull();
      expect(component.advancedForm.getRawValue()).toEqual(NOVEMBER);
    });

    it('aplica o período com hora, mantendo busca e ação, e fecha o modal', () => {
      create({ busca: 'refri', acao: 'ENTRADA_ESTOQUE_APP', period: NOVEMBER });
      openModal();
      const period = { dataInicial: '2026-11-01', horaInicial: '08:00', dataFinal: '2026-11-30', horaFinal: '18:30' };
      component.advancedForm.setValue(period);

      component.applyAdvanced();
      fixture.detectChanges();

      expect(emitted).toEqual([{ busca: 'refri', acao: 'ENTRADA_ESTOQUE_APP', period }]);
      expect(component.advancedOpen()).toBeFalse();
      expect(element().querySelector('.modal-backdrop')).toBeNull();
      expect(element().querySelector('.period')?.textContent).toContain('01/11/2026 08:00 a 30/11/2026 18:30');
    });

    it('recusa hora sem a data correspondente e período invertido, sem emitir', () => {
      create();
      const cases: Array<[Partial<typeof NOVEMBER>, string]> = [
        [{ horaInicial: '08:00' }, 'Informe a data inicial junto com a hora inicial.'],
        [{ horaFinal: '08:00' }, 'Informe a data final junto com a hora final.'],
        [{ dataInicial: '2026-11-30', dataFinal: '2026-11-01' }, 'O início do período não pode ser posterior ao fim.'],
        [{ dataInicial: '2026-11-30', horaInicial: '18:00', dataFinal: '2026-11-30', horaFinal: '08:00' },
          'O início do período não pode ser posterior ao fim.']
      ];
      for (const [values, message] of cases) {
        component.openAdvanced();
        component.advancedForm.setValue({ ...NO_PERIOD, ...values });
        component.applyAdvanced();

        expect(component.advancedError()).withContext(message).toBe(message);
        expect(component.advancedOpen()).toBeTrue();
        component.closeAdvanced();
      }
      expect(emitted).toEqual([]);
    });

    it('aceita o mesmo minuto como início e fim, e período sem hora', () => {
      create();
      component.openAdvanced();
      component.advancedForm.setValue({
        dataInicial: '2026-11-30', horaInicial: '10:05', dataFinal: '2026-11-30', horaFinal: '10:05'
      });
      component.applyAdvanced();
      component.openAdvanced();
      component.advancedForm.setValue({ ...NO_PERIOD, dataInicial: '2026-11-30', dataFinal: '2026-11-30' });
      component.applyAdvanced();

      expect(emitted.length).toBe(2);
      expect(component.advancedError()).toBe('');
    });

    it('mostra a mensagem de erro dentro do modal', () => {
      create();
      openModal();
      component.advancedForm.setValue({ ...NO_PERIOD, horaInicial: '08:00' });
      component.applyAdvanced();
      fixture.detectChanges();

      expect(element().querySelector('.modal-error')?.textContent).toContain('data inicial');
    });

    it('descarta o rascunho e o erro ao fechar sem aplicar', () => {
      create();
      component.openAdvanced();
      component.advancedForm.setValue({ ...NO_PERIOD, horaFinal: '10:00' });
      component.applyAdvanced();
      component.closeAdvanced();

      component.openAdvanced();

      expect(component.advancedForm.getRawValue()).toEqual(NOVEMBER);
      expect(component.advancedError()).toBe('');
      expect(emitted).toEqual([]);
    });

    it('"Usar o mês atual" refaz o rascunho, mas só aplica ao tocar em Aplicar', () => {
      create({ ...DEFAULT_FILTERS, period: NO_PERIOD });
      component.openAdvanced();
      component.advancedForm.setValue({
        dataInicial: '2026-01-05', horaInicial: '08:00', dataFinal: '2026-01-06', horaFinal: '10:00'
      });

      component.useCurrentMonth();

      expect(component.advancedForm.getRawValue()).toEqual(NOVEMBER);
      expect(emitted).toEqual([]);
    });

    it('"Todas as datas" remove o período e fecha o modal', () => {
      create({ busca: 'refri', acao: '', period: NOVEMBER });
      const dialog = openModal();

      Array.from(dialog.querySelectorAll<HTMLButtonElement>('.actions button'))
        .find((button) => button.textContent?.includes('Todas as datas'))!.click();
      fixture.detectChanges();

      expect(emitted).toEqual([{ busca: 'refri', acao: '', period: NO_PERIOD }]);
      expect(component.advancedOpen()).toBeFalse();
      expect(element().querySelector('.period')).toBeNull();
    });

    it('fecha ao tocar fora dele, mas não ao tocar dentro', () => {
      create();
      openModal();

      (element().querySelector('.advanced-modal') as HTMLElement).click();
      expect(component.advancedOpen()).toBeTrue();

      (element().querySelector('.modal-backdrop') as HTMLElement).click();
      expect(component.advancedOpen()).toBeFalse();
    });
  });
});
