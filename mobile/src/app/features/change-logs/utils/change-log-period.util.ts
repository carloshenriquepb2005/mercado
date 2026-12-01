import { InjectionToken } from '@angular/core';

export interface LogPeriod {
  /** Formato yyyy-MM-dd. */
  dataInicial: string;
  /** Formato HH:mm; vazio = começo do dia. */
  horaInicial: string;
  /** Formato yyyy-MM-dd (dia inclusivo). */
  dataFinal: string;
  /** Formato HH:mm; vazio = fim do dia. */
  horaFinal: string;
}

export const NO_PERIOD: LogPeriod = { dataInicial: '', horaInicial: '', dataFinal: '', horaFinal: '' };

/** Data atual do aparelho. Injetável para os testes não dependerem do dia em que rodam. */
export const CURRENT_DATE = new InjectionToken<() => Date>('CURRENT_DATE', {
  providedIn: 'root',
  factory: () => () => new Date()
});

const pad = (value: number): string => String(value).padStart(2, '0');

const isoDate = (year: number, monthIndex: number, day: number): string =>
  `${year}-${pad(monthIndex + 1)}-${pad(day)}`;

/** Do primeiro ao último dia do mês da data informada, sem hora (dias inteiros). */
export function monthPeriod(date: Date): LogPeriod {
  const year = date.getFullYear();
  const monthIndex = date.getMonth();
  const lastDay = new Date(year, monthIndex + 1, 0).getDate();
  return {
    dataInicial: isoDate(year, monthIndex, 1),
    horaInicial: '',
    dataFinal: isoDate(year, monthIndex, lastDay),
    horaFinal: ''
  };
}

/** Texto do período aplicado, ex.: "01/11/2026 a 30/11/2026" ou "01/11/2026 08:00 a 30/11/2026 18:30". */
export function formatPeriod(period: LogPeriod): string {
  const start = period.dataInicial ? formatBoundary(period.dataInicial, period.horaInicial) : '';
  const end = period.dataFinal ? formatBoundary(period.dataFinal, period.horaFinal) : '';
  if (start && end) return `${start} a ${end}`;
  if (start) return `a partir de ${start}`;
  if (end) return `até ${end}`;
  return '';
}

function formatBoundary(isoDay: string, hour: string): string {
  const [year, month, day] = isoDay.split('-');
  const date = `${day}/${month}/${year}`;
  return hour ? `${date} ${hour}` : date;
}
