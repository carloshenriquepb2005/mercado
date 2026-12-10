const stockFormatter = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 0, maximumFractionDigits: 3 });

/** Estoque no formato brasileiro, sem casas sobrando: 111 → "111", 12.642 → "12,642", 1.5 → "1,5". */
export function formatStock(value: number): string {
  return stockFormatter.format(value);
}
