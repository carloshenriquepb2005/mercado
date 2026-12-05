import type { Instalacao } from './tipos';

export const DIA = 86_400;
export const DIAS_TESTE = 30;
/** Por quanto tempo um token vale sem renovação (tolerância a quedas de internet). */
export const DIAS_ALUGUEL = 7;
export const HORAS_SEM_CONTATO_ALERTA = 24;

const PESOS_DV1 = [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];
const PESOS_DV2 = [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];

export class ErroNegocio extends Error {
  constructor(readonly status: number, readonly code: string, message: string) {
    super(message);
  }
}

/** Remove a máscara e passa para maiúsculas. Aceita o CNPJ numérico e o alfanumérico (jul/2026). */
export function normalizarCnpj(valor: unknown): string {
  return typeof valor === 'string' ? valor.replace(/[.\-/\s]/g, '').toUpperCase() : '';
}

export function cnpjValido(cnpj: string): boolean {
  if (!/^[0-9A-Z]{12}[0-9]{2}$/.test(cnpj) || new Set(cnpj).size === 1) return false;
  const dv = (pesos: number[]): number => {
    const soma = pesos.reduce((total, peso, i) => total + (cnpj.charCodeAt(i) - 48) * peso, 0);
    const resto = soma % 11;
    return resto < 2 ? 0 : 11 - resto;
  };
  return dv(PESOS_DV1) === Number(cnpj[12]) && dv(PESOS_DV2) === Number(cnpj[13]);
}

export function formatarCnpj(cnpj: string): string {
  return /^[0-9A-Z]{14}$/.test(cnpj)
    ? `${cnpj.slice(0, 2)}.${cnpj.slice(2, 5)}.${cnpj.slice(5, 8)}/${cnpj.slice(8, 12)}-${cnpj.slice(12)}`
    : cnpj;
}

export function normalizarEmail(valor: unknown): string {
  return typeof valor === 'string' ? valor.trim().toLowerCase() : '';
}

export function emailValido(email: string): boolean {
  return email.length <= 254 && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

export function fingerprintValido(valor: unknown): valor is string {
  return typeof valor === 'string' && /^[0-9a-f]{64}$/.test(valor);
}

export function versaoApp(valor: unknown): string | null {
  return typeof valor === 'string' && valor.trim() !== '' ? valor.trim().slice(0, 32) : null;
}

/**
 * Conteúdo do token. O contrato é fixo e é lido pelo backend Java (LicencaService):
 * v1|cnpj|tipo|situacao|inicioTeste|expiraEm|emitidoEm|validoAte|fingerprintHash
 */
export function payloadToken(instalacao: Instalacao, fingerprint: string, agora: number): string {
  return [
    'v1',
    instalacao.cnpj,
    instalacao.tipo,
    instalacao.situacao,
    instalacao.inicio_teste,
    instalacao.expira_em ?? '',
    agora,
    agora + DIAS_ALUGUEL * DIA,
    fingerprint
  ].join('|');
}

export type DecisaoTeste =
  | { acao: 'criar' }
  | { acao: 'restaurar'; instalacao: Instalacao }
  | { acao: 'vincular'; instalacao: Instalacao }
  | { acao: 'recusar'; code: string; message: string };

/**
 * Um teste por CNPJ e por máquina:
 * - a mesma máquina com o mesmo CNPJ recebe de volta o mesmo período (arquivo apagado, reinstalação);
 * - uma máquina já usada por outro CNPJ é recusada;
 * - um CNPJ já usado é recusado, a menos que o painel tenha liberado a troca de máquina.
 */
export function decidirTeste(porMaquina: Instalacao | null, porCnpj: Instalacao | null,
  cnpj: string): DecisaoTeste {
  if (porMaquina) {
    return porMaquina.cnpj === cnpj
      ? { acao: 'restaurar', instalacao: porMaquina }
      : { acao: 'recusar', code: 'MAQUINA_JA_UTILIZADA',
        message: 'Esta máquina já utilizou o período de teste com outro CNPJ. Entre em contato com o suporte.' };
  }
  if (porCnpj) {
    return porCnpj.fingerprint_hash === null
      ? { acao: 'vincular', instalacao: porCnpj }
      : { acao: 'recusar', code: 'TESTE_JA_UTILIZADO',
        message: 'Este CNPJ já utilizou o período de teste. Entre em contato para contratar a licença.' };
  }
  return { acao: 'criar' };
}

export type RotuloSituacao = 'Teste ativo' | 'Teste expirado' | 'Pago' | 'Pago expirado' | 'Bloqueado';

export interface Resumo {
  rotulo: RotuloSituacao;
  classe: 'ok' | 'alerta' | 'erro';
  diasRestantes: number | null;
  semContato: boolean;
  maquinaLiberada: boolean;
}

export function resumir(instalacao: Instalacao, agora: number): Resumo {
  const diasRestantes = instalacao.expira_em === null
    ? null
    : Math.max(0, Math.ceil((instalacao.expira_em - agora) / DIA));
  const expirada = instalacao.expira_em !== null && agora >= instalacao.expira_em;
  let rotulo: RotuloSituacao;
  if (instalacao.situacao === 'REVOGADA') rotulo = 'Bloqueado';
  else if (instalacao.tipo === 'TESTE') rotulo = expirada ? 'Teste expirado' : 'Teste ativo';
  else rotulo = expirada ? 'Pago expirado' : 'Pago';
  const classe = rotulo === 'Pago' ? 'ok'
    : rotulo === 'Teste ativo' ? (diasRestantes !== null && diasRestantes <= 7 ? 'alerta' : 'ok')
      : 'erro';
  return {
    rotulo,
    classe,
    diasRestantes,
    semContato: instalacao.ultimo_contato === null
      || agora - instalacao.ultimo_contato > HORAS_SEM_CONTATO_ALERTA * 3600,
    maquinaLiberada: instalacao.fingerprint_hash === null
  };
}

/** Estende a partir do término atual ou de agora, o que for mais tarde (teste vencido volta a valer). */
export function estenderAte(instalacao: Instalacao, dias: number, agora: number): number {
  if (!Number.isInteger(dias) || dias < 1 || dias > 365) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Informe de 1 a 365 dias.');
  }
  if (instalacao.expira_em === null) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Esta licença não tem data de término.');
  }
  return Math.max(instalacao.expira_em, agora) + dias * DIA;
}

/** "AAAA-MM-DD" num horário de Brasília, em segundos. Recusa formato e datas inexistentes (31/02). */
function instanteBrasilia(data: string, hora: string): number {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(data);
  const dia = match ? new Date(Date.UTC(Number(match[1]), Number(match[2]) - 1, Number(match[3]))) : null;
  if (!match || !dia || dia.getUTCMonth() !== Number(match[2]) - 1 || dia.getUTCDate() !== Number(match[3])) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Informe uma data válida.');
  }
  return Math.floor(Date.parse(`${data}T${hora}-03:00`) / 1000);
}

/** "AAAA-MM-DD" → fim do dia no horário de Brasília; vazio → sem data de término. */
export function fimDoDia(data: string): number | null {
  return data === '' ? null : instanteBrasilia(data, '23:59:59');
}

/** "AAAA-MM-DD" → início do dia no horário de Brasília. */
export function inicioDoDia(data: string): number {
  return instanteBrasilia(data, '00:00:00');
}

/** Término do teste definido no painel: data obrigatória, fim do dia em Brasília. */
export function terminoTeste(data: string): number {
  const ate = fimDoDia(data);
  if (ate === null) throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Informe até quando vale o teste.');
  return ate;
}

/** Novo período de teste completo a partir de agora (o início do teste passa a ser agora). */
export function reiniciarTeste(agora: number): { tipo: 'TESTE'; inicio_teste: number; expira_em: number } {
  return { tipo: 'TESTE', inicio_teste: agora, expira_em: agora + DIAS_TESTE * DIA };
}

export const EVENTOS_POR_PAGINA = 20;

export interface FiltroHistorico {
  /** Valores digitados ("AAAA-MM-DD" ou vazio), para preencher o formulário de novo. */
  deTexto: string;
  ateTexto: string;
  de: number | null;
  ate: number | null;
  pagina: number;
}

/** Lê ?de=AAAA-MM-DD&ate=AAAA-MM-DD&pagina=N do histórico; datas em Brasília, dias inteiros. */
export function filtroHistorico(parametros: URLSearchParams): FiltroHistorico {
  const deTexto = (parametros.get('de') ?? '').trim();
  const ateTexto = (parametros.get('ate') ?? '').trim();
  const de = deTexto === '' ? null : inicioDoDia(deTexto);
  const ate = fimDoDia(ateTexto);
  if (de !== null && ate !== null && de > ate) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'A data inicial não pode ser posterior à final.');
  }
  const pagina = Number(parametros.get('pagina') ?? '1');
  return { deTexto, ateTexto, de, ate, pagina: Number.isInteger(pagina) && pagina >= 1 ? pagina : 1 };
}

/** Liberação da troca de máquina: guarda a máquina atual para permitir reverter. */
export function liberarMaquina(instalacao: Instalacao): Pick<Instalacao, 'fingerprint_hash' | 'fingerprint_anterior'> {
  if (instalacao.fingerprint_hash === null) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'A troca de máquina já está liberada.');
  }
  return { fingerprint_hash: null, fingerprint_anterior: instalacao.fingerprint_hash };
}

/**
 * Reverte a liberação: devolve a licença à máquina anterior, se nenhuma máquina nova foi vinculada e se a
 * anterior não passou a pertencer a outro mercado.
 */
export function reverterLiberacao(instalacao: Instalacao, donoDaMaquinaAnterior: Instalacao | null):
  Pick<Instalacao, 'fingerprint_hash' | 'fingerprint_anterior'> {
  if (instalacao.fingerprint_hash !== null) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'A troca de máquina não está liberada.');
  }
  if (instalacao.fingerprint_anterior === null) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS',
      'Não há máquina anterior registrada para esta liberação. Ative a licença no computador do mercado.');
  }
  if (donoDaMaquinaAnterior !== null) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'O computador anterior já está vinculado a outro mercado.');
  }
  return { fingerprint_hash: instalacao.fingerprint_anterior, fingerprint_anterior: null };
}
