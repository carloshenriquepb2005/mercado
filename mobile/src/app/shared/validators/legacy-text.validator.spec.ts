import { FormControl } from '@angular/forms';
import { latin1Validator, notBlankValidator } from './legacy-text.validator';

describe('legacy text validators', () => {
  it('recusa texto vazio ou só com espaços', () => {
    expect(notBlankValidator(new FormControl('   '))).toEqual({ blank: true });
    expect(notBlankValidator(new FormControl(''))).toEqual({ blank: true });
    expect(notBlankValidator(new FormControl(' ab '))).toBeNull();
    expect(notBlankValidator(new FormControl(null))).toBeNull();
  });

  it('aceita caracteres do latin1 e recusa os demais', () => {
    expect(latin1Validator(new FormControl('João Conceição €'))).toBeNull();
    expect(latin1Validator(new FormControl('abc123'))).toBeNull();
    expect(latin1Validator(new FormControl('Maria 😀'))).toEqual({ latin1: true });
    expect(latin1Validator(new FormControl('中文'))).toEqual({ latin1: true });
    expect(latin1Validator(new FormControl(null))).toBeNull();
  });
});
