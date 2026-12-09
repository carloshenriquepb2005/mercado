import { env } from 'cloudflare:workers';
import { tratar } from '../src/index';
import type { Env } from '../src/tipos';

export const ENV = env as unknown as Env;
export const AGORA = 1_796_299_200; // 2026-12-03T12:00:00Z
export const DIA = 86_400;

/** Completa os dígitos verificadores de uma base de 12 caracteres. */
export function cnpj(base: string): string {
  const dv = (valor: string, pesos: number[]): number => {
    const resto = pesos.reduce((total, peso, i) => total + (valor.charCodeAt(i) - 48) * peso, 0) % 11;
    return resto < 2 ? 0 : 11 - resto;
  };
  const d1 = dv(base, [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2]);
  return `${base}${d1}${dv(`${base}${d1}`, [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2])}`;
}

export function fp(caractere: string): string {
  return caractere.repeat(64 / caractere.length);
}

export function post(caminho: string, corpo: unknown, agora = AGORA): Promise<Response> {
  return tratar(new Request(`https://licencas.test${caminho}`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(corpo)
  }), ENV, agora);
}

export function payload(token: string): string[] {
  const parte = token.split('.')[0].replace(/-/g, '+').replace(/_/g, '/');
  return new TextDecoder().decode(Uint8Array.from(atob(parte + '='.repeat((4 - parte.length % 4) % 4)),
    (c) => c.charCodeAt(0))).split('|');
}
