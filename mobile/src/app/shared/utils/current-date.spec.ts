import { localIsoDate } from './current-date';

describe('localIsoDate', () => {
  it('usa a data local com mês e dia em dois dígitos', () => {
    expect(localIsoDate(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05');
    expect(localIsoDate(new Date(2026, 11, 31, 0, 0))).toBe('2026-12-31');
  });
});
