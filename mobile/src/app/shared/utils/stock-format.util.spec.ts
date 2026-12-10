import { formatStock } from './stock-format.util';

describe('formatStock', () => {
  it('usa vírgula decimal e não mostra casas sobrando', () => {
    expect(formatStock(111)).toBe('111');
    expect(formatStock(12.642)).toBe('12,642');
    expect(formatStock(1.5)).toBe('1,5');
    expect(formatStock(-0.292)).toBe('-0,292');
  });

  it('separa milhares com ponto', () => {
    expect(formatStock(9999999.999)).toBe('9.999.999,999');
  });
});
