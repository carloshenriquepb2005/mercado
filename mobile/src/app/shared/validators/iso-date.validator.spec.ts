import { FormControl } from '@angular/forms';
import { notBeforeDateValidator, optionalIsoDateValidator } from './iso-date.validator';

describe('optionalIsoDateValidator', () => {
  const validate = (value: string | null) => optionalIsoDateValidator(new FormControl(value));

  it('aceita vazio como data não informada', () => {
    expect(validate('')).toBeNull();
    expect(validate(null)).toBeNull();
    expect(validate('   ')).toBeNull();
  });

  it('aceita datas reais, incluindo 29/02 de ano bissexto', () => {
    expect(validate('2027-03-15')).toBeNull();
    expect(validate('2028-02-29')).toBeNull();
  });

  it('rejeita formato incorreto e datas inexistentes', () => {
    for (const value of ['15/03/2027', '2027-3-15', '2027-02-30', '2027-13-01', '2027-00-10', '1800-01-01', 'abc']) {
      expect(validate(value)).withContext(value).toEqual({ isoDate: true });
    }
  });
});

describe('notBeforeDateValidator', () => {
  const validate = (value: string | null, today = '2026-12-09') =>
    notBeforeDateValidator(() => today)(new FormControl(value));

  it('aceita vazio, hoje e datas futuras', () => {
    expect(validate('')).toBeNull();
    expect(validate(null)).toBeNull();
    expect(validate('2026-12-09')).toBeNull();
    expect(validate('2026-12-10')).toBeNull();
    expect(validate('2027-01-01')).toBeNull();
  });

  it('rejeita datas anteriores a hoje', () => {
    for (const value of ['2026-12-08', '2026-11-30', '2025-12-31']) {
      expect(validate(value)).withContext(value).toEqual({ pastDate: true });
    }
  });

  it('deixa o formato inválido para o validador de data', () => {
    expect(validate('08/12/2026')).toBeNull();
  });

  it('usa a data do momento da validação', () => {
    let today = '2026-12-09';
    const control = new FormControl('2026-12-09', { validators: notBeforeDateValidator(() => today) });
    expect(control.errors).toBeNull();

    today = '2026-12-10';
    control.updateValueAndValidity();
    expect(control.errors).toEqual({ pastDate: true });
  });
});
