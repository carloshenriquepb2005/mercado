import { InjectionToken } from '@angular/core';

/** Data atual do aparelho. Injetável para os testes não dependerem do dia em que rodam. */
export const CURRENT_DATE = new InjectionToken<() => Date>('CURRENT_DATE', {
  providedIn: 'root',
  factory: () => () => new Date()
});

/** Data local (fuso do aparelho) no formato yyyy-MM-dd, o mesmo usado pelo campo de data. */
export function localIsoDate(date: Date): string {
  const pad = (value: number): string => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}
