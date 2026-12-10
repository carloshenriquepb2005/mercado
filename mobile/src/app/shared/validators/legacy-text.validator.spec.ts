import { FormControl } from '@angular/forms';
import { latin1Validator, noEdgeSpacesValidator, notBlankValidator, optionalNotBlankValidator } from './legacy-text.validator';

describe('legacy text validators', () => {
  it('recusa texto vazio ou só com espaços', () => {
    expect(notBlankValidator(new FormControl('   '))).toEqual({ blank: true });
    expect(notBlankValidator(new FormControl(''))).toEqual({ blank: true });
    expect(notBlankValidator(new FormControl(' ab '))).toBeNull();
    expect(notBlankValidator(new FormControl(null))).toBeNull();
  });

  it('aceita vazio em campo opcional, mas não texto só com espaços', () => {
    expect(optionalNotBlankValidator(new FormControl(''))).toBeNull();
    expect(optionalNotBlankValidator(new FormControl(null))).toBeNull();
    expect(optionalNotBlankValidator(new FormControl('nova'))).toBeNull();
    expect(optionalNotBlankValidator(new FormControl('   '))).toEqual({ blank: true });
  });

  it('aceita caracteres do latin1 e recusa os demais', () => {
    expect(latin1Validator(new FormControl('João Conceição €'))).toBeNull();
    expect(latin1Validator(new FormControl('abc123'))).toBeNull();
    expect(latin1Validator(new FormControl('Maria 😀'))).toEqual({ latin1: true });
    expect(latin1Validator(new FormControl('中文'))).toEqual({ latin1: true });
    expect(latin1Validator(new FormControl(null))).toBeNull();
  });

  it('recusa senha que começa ou termina com espaço, aceitando espaços internos', () => {
    expect(noEdgeSpacesValidator(new FormControl('a b'))).toBeNull();
    expect(noEdgeSpacesValidator(new FormControl(''))).toBeNull();
    expect(noEdgeSpacesValidator(new FormControl(null))).toBeNull();
    expect(noEdgeSpacesValidator(new FormControl('abc '))).toEqual({ edgeSpaces: true });
    expect(noEdgeSpacesValidator(new FormControl(' abc'))).toEqual({ edgeSpaces: true });
  });
});
