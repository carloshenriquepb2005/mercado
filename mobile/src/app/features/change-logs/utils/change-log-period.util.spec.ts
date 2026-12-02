import { defaultLogFilters, formatPeriod, hasActiveFilters, monthPeriod, NO_PERIOD } from './change-log-period.util';

describe('change-log-period.util', () => {
  describe('defaultLogFilters e hasActiveFilters', () => {
    it('começa sem busca, com todas as ações e o mês da data informada', () => {
      expect(defaultLogFilters(new Date(2026, 10, 15))).toEqual({
        busca: '', acao: '', period: { dataInicial: '2026-11-01', horaInicial: '', dataFinal: '2026-11-30', horaFinal: '' }
      });
    });

    it('considera ativo qualquer filtro: busca, ação ou qualquer parte do período', () => {
      const empty = { busca: '', acao: '' as const, period: NO_PERIOD };
      expect(hasActiveFilters(empty)).toBeFalse();
      expect(hasActiveFilters({ ...empty, busca: 'refri' })).toBeTrue();
      expect(hasActiveFilters({ ...empty, acao: 'ENTRADA_ESTOQUE_APP' })).toBeTrue();
      expect(hasActiveFilters({ ...empty, period: { ...NO_PERIOD, dataInicial: '2026-11-01' } })).toBeTrue();
      expect(hasActiveFilters({ ...empty, period: { ...NO_PERIOD, horaInicial: '08:00' } })).toBeTrue();
      expect(hasActiveFilters({ ...empty, period: { ...NO_PERIOD, dataFinal: '2026-11-30' } })).toBeTrue();
      expect(hasActiveFilters({ ...empty, period: { ...NO_PERIOD, horaFinal: '18:00' } })).toBeTrue();
    });
  });

  describe('monthPeriod', () => {
    it('vai do primeiro ao último dia do mês, em dias inteiros', () => {
      expect(monthPeriod(new Date(2026, 10, 15, 14, 30))).toEqual({
        dataInicial: '2026-11-01', horaInicial: '', dataFinal: '2026-11-30', horaFinal: ''
      });
    });

    it('usa 31 dias nos meses longos e acerta fevereiro em ano comum e bissexto', () => {
      expect(monthPeriod(new Date(2026, 11, 1)).dataFinal).toBe('2026-12-31');
      expect(monthPeriod(new Date(2026, 1, 10)).dataFinal).toBe('2026-02-28');
      expect(monthPeriod(new Date(2028, 1, 10)).dataFinal).toBe('2028-02-29');
    });

    it('continua no mês certo no primeiro e no último dia, e em janeiro', () => {
      expect(monthPeriod(new Date(2026, 10, 1, 0, 0))).toEqual(jasmine.objectContaining({
        dataInicial: '2026-11-01', dataFinal: '2026-11-30'
      }));
      expect(monthPeriod(new Date(2026, 10, 30, 23, 59))).toEqual(jasmine.objectContaining({
        dataInicial: '2026-11-01', dataFinal: '2026-11-30'
      }));
      expect(monthPeriod(new Date(2027, 0, 5))).toEqual(jasmine.objectContaining({
        dataInicial: '2027-01-01', dataFinal: '2027-01-31'
      }));
    });
  });

  describe('formatPeriod', () => {
    it('mostra o período em dd/MM/yyyy, com a hora quando houver', () => {
      expect(formatPeriod({ dataInicial: '2026-11-01', horaInicial: '', dataFinal: '2026-11-30', horaFinal: '' }))
        .toBe('01/11/2026 a 30/11/2026');
      expect(formatPeriod({
        dataInicial: '2026-11-01', horaInicial: '08:00', dataFinal: '2026-11-30', horaFinal: '18:30'
      })).toBe('01/11/2026 08:00 a 30/11/2026 18:30');
    });

    it('descreve períodos abertos de um dos lados', () => {
      expect(formatPeriod({ ...NO_PERIOD, dataInicial: '2026-11-01' })).toBe('a partir de 01/11/2026');
      expect(formatPeriod({ ...NO_PERIOD, dataFinal: '2026-11-30', horaFinal: '10:00' }))
        .toBe('até 30/11/2026 10:00');
    });

    it('devolve texto vazio sem período', () => {
      expect(formatPeriod(NO_PERIOD)).toBe('');
    });
  });
});
