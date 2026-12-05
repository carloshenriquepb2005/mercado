import { isCnpjComplete, maskCnpjInput } from './cnpj.util';

describe('cnpj.util', () => {
  it('aplica a máscara ao CNPJ numérico conforme a digitação', () => {
    expect(maskCnpjInput('11')).toBe('11');
    expect(maskCnpjInput('112')).toBe('11.2');
    expect(maskCnpjInput('112223')).toBe('11.222.3');
    expect(maskCnpjInput('112223330')).toBe('11.222.333/0');
    expect(maskCnpjInput('1122233300018')).toBe('11.222.333/0001-8');
    expect(maskCnpjInput('11.222.333/0001-81999')).toBe('11.222.333/0001-81');
  });

  it('aceita o CNPJ alfanumérico, com dígitos verificadores numéricos', () => {
    expect(maskCnpjInput('12abc34501de35')).toBe('12.ABC.345/01DE-35');
    expect(maskCnpjInput('12ABC34501DEXY')).toBe('12.ABC.345/01DE');
    expect(maskCnpjInput('12 ABC!345')).toBe('12.ABC.345');
  });

  it('reconhece o CNPJ completo', () => {
    expect(isCnpjComplete('11.222.333/0001-81')).toBeTrue();
    expect(isCnpjComplete('12.ABC.345/01DE-35')).toBeTrue();
    expect(isCnpjComplete('11.222.333/0001-8')).toBeFalse();
  });
});
