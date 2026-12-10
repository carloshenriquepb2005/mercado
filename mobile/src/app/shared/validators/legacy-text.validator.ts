import type { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

// Caracteres representáveis no "latin1" do MySQL (windows-1252). Espelha a regra do backend, só para UX.
const LATIN1_PATTERN = new RegExp(
  '^[\\u0000-\\u007F\\u00A0-\\u00FF\\u20AC\\u201A\\u0192\\u201E\\u2026\\u2020\\u2021\\u02C6\\u2030\\u0160'
  + '\\u2039\\u0152\\u017D\\u2018\\u2019\\u201C\\u201D\\u2022\\u2013\\u2014\\u02DC\\u2122\\u0161\\u203A'
  + '\\u0153\\u017E\\u0178]*$'
);

export const notBlankValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  typeof control.value === 'string' && control.value.trim().length === 0 ? { blank: true } : null;

/** Vazio é aceito (campo opcional); texto só com espaços não. */
export const optionalNotBlankValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  typeof control.value === 'string' && control.value.length > 0 && control.value.trim().length === 0
    ? { blank: true }
    : null;

export const latin1Validator: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  typeof control.value === 'string' && !LATIN1_PATTERN.test(control.value) ? { latin1: true } : null;

/**
 * Senha sem espaço no começo ou no fim: a coluna SENHA é CHAR no legado (o espaço do fim some ao gravar)
 * e o login compara a senha exata. Espelha a regra do backend, só para UX.
 */
export const noEdgeSpacesValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  typeof control.value === 'string' && control.value.length > 0 && control.value !== control.value.trim()
    ? { edgeSpaces: true }
    : null;
