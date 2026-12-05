/** Aceita o CNPJ numérico e o alfanumérico (a partir de julho de 2026): 12 caracteres + 2 dígitos. */
export function maskCnpjInput(value: string): string {
  const raw = value.toUpperCase().replace(/[^0-9A-Z]/g, '');
  const base = raw.slice(0, 12);
  const digits = raw.slice(12).replace(/\D/g, '').slice(0, 2);
  const clean = base + digits;
  const parts = [clean.slice(0, 2), clean.slice(2, 5), clean.slice(5, 8), clean.slice(8, 12), clean.slice(12, 14)];
  let masked = parts[0];
  if (parts[1]) masked += `.${parts[1]}`;
  if (parts[2]) masked += `.${parts[2]}`;
  if (parts[3]) masked += `/${parts[3]}`;
  if (parts[4]) masked += `-${parts[4]}`;
  return masked;
}

export function isCnpjComplete(value: string): boolean {
  return /^[0-9A-Z]{12}[0-9]{2}$/.test(value.replace(/[.\-/]/g, ''));
}
