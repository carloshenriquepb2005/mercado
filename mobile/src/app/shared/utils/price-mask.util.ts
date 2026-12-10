/**
 * Converte o texto digitado em um número com `fractionDigits` casas fixas: mantém só dígitos,
 * descarta zeros à esquerda, limita a `maxDigits` dígitos e desloca a vírgula automaticamente.
 * Retorna '' quando não há dígitos.
 */
export const maskDecimalDigits = (rawValue: string | null | undefined, maxDigits: number,
  fractionDigits: number): string => {
  const digits = String(rawValue ?? '')
    .replace(/\D/g, '')
    .replace(/^0+/, '')
    .slice(0, maxDigits);
  if (!digits) return '';

  const paddedDigits = digits.padStart(fractionDigits + 1, '0');
  return `${paddedDigits.slice(0, -fractionDigits)},${paddedDigits.slice(-fractionDigits)}`;
};

/** Preço com duas casas fixas; `maxDigits` padrão dez (oito inteiros + centavos). */
export const maskPriceDigits = (rawValue: string | null | undefined, maxDigits = 10): string =>
  maskDecimalDigits(rawValue, maxDigits, 2);

/**
 * Quantidade com três casas fixas (gramas em produtos por KG) e até sete dígitos inteiros, o limite
 * de `ESTOQUE_ATUAL` (decimal(10,3)).
 */
export const maskQuantityDigits = (rawValue: string | null | undefined): string =>
  maskDecimalDigits(rawValue, 10, 3);

/** Converte texto numérico em formato brasileiro ou com ponto (ex.: '10,50') para número. */
export const parseDecimal = (rawValue: string | null | undefined): number =>
  Number(String(rawValue ?? '').trim().replace(',', '.'));
