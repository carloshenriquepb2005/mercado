import type { AcaoLog } from '../models/change-log';

export const ACTION_LABELS: Readonly<Record<AcaoLog, string>> = {
  ALTERACAO_PRECO_APP: 'Alteração de preço',
  ENTRADA_ESTOQUE_APP: 'Entrada no estoque'
};

const FIELD_LABELS: Readonly<Record<string, string>> = {
  PRECO_UNITARIO: 'Preço de venda',
  PRECO_CUSTO: 'Preço de custo',
  ESTOQUE_ATUAL: 'Estoque',
  DATA_VENCIMENTO: 'Vencimento'
};

const EMPTY_VALUE = '—';

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const stock = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 3, maximumFractionDigits: 3 });

export function formatLogField(campo: string): string {
  return FIELD_LABELS[campo] ?? campo;
}

/** Valores chegam como texto (a coluna é varchar); o formato depende do campo alterado. */
export function formatLogValue(campo: string, valor: string | null): string {
  if (valor === null || valor === '') return EMPTY_VALUE;
  if (campo === 'PRECO_UNITARIO' || campo === 'PRECO_CUSTO') return formatNumber(valor, currency);
  if (campo === 'ESTOQUE_ATUAL') return formatNumber(valor, stock);
  if (campo === 'DATA_VENCIMENTO') return formatIsoDate(valor);
  return valor;
}

/** Converte 2026-11-30T10:15:30 em 30/11/2026 10:15:30 sem passar por Date (evita deslocamento de fuso). */
export function formatLogDateTime(iso: string): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?/.exec(iso);
  if (!match) return iso;
  const [, year, month, day, hour, minute, second = '00'] = match;
  return `${day}/${month}/${year} ${hour}:${minute}:${second}`;
}

function formatNumber(value: string, formatter: Intl.NumberFormat): string {
  const number = Number(value);
  return Number.isFinite(number) ? formatter.format(number) : value;
}

function formatIsoDate(value: string): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  return match ? `${match[3]}/${match[2]}/${match[1]}` : value;
}
