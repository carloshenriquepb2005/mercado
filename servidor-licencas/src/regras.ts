import type { Instalacao, UsoDiario } from './tipos';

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

/** Primeira versão do app que envia a contagem de logins ao servidor (mantenha igual ao pom.xml dessa release). */
export const VERSAO_COM_CONTAGEM_LOGINS = '1.1.0';

/** Compara versões "x.y.z" numericamente; texto que não for versão (ou ausente) devolve null. */
export function compararVersoes(a: string | null, b: string): number | null {
  const partes = (texto: string | null): number[] | null => {
    const encontrado = texto === null ? null : /^v?(\d+(?:\.\d+){0,2})/.exec(texto.trim());
    return encontrado ? encontrado[1].split('.').map(Number) : null;
  };
  const x = partes(a);
  const y = partes(b);
  if (x === null || y === null) return null;
  for (let i = 0; i < 3; i++) {
    const diferenca = (x[i] ?? 0) - (y[i] ?? 0);
    if (diferenca !== 0) return Math.sign(diferenca);
  }
  return 0;
}

/** O app dessa versão ainda não conta logins: "sem dados" no painel é esperado até atualizar o app. */
export function versaoSemContagemLogins(versao: string | null): boolean {
  return compararVersoes(versao, VERSAO_COM_CONTAGEM_LOGINS) === -1;
}

/**
 * Conteúdo do token. O contrato é fixo e é lido pelo backend Java (LicencaService):
 * v1|cnpj|tipo|situacao|inicioTeste|expiraEm|emitidoEm|validoAte|fingerprintHash
 */
export function payloadToken(instalacao: Instalacao, fingerprint: string, agora: number): string {
  // Desativação agendada: o token não vale além da data, mesmo que o mercado fique sem internet.
  const agendada = instalacao.excluido_em !== null && instalacao.excluido_em > agora ? instalacao.excluido_em : null;
  const aluguel = agora + DIAS_ALUGUEL * DIA;
  return [
    'v1',
    instalacao.cnpj,
    instalacao.tipo,
    excluida(instalacao, agora) ? 'REVOGADA' : instalacao.situacao,
    instalacao.inicio_teste,
    instalacao.expira_em ?? '',
    agora,
    agendada === null ? aluguel : Math.min(aluguel, agendada),
    fingerprint
  ].join('|');
}

/** Excluído (soft delete) a partir do instante de `excluido_em`; antes disso, a exclusão está só agendada. */
export function excluida(instalacao: Instalacao, agora: number): boolean {
  return instalacao.excluido_em !== null && instalacao.excluido_em <= agora;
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

export type RotuloSituacao =
  'Teste ativo' | 'Teste expirado' | 'Pago' | 'Pago expirado' | 'Bloqueado' | 'Excluído';

export interface Resumo {
  rotulo: RotuloSituacao;
  classe: 'ok' | 'alerta' | 'erro';
  diasRestantes: number | null;
  semContato: boolean;
  maquinaLiberada: boolean;
  /** Quando a desativação agendada vai acontecer, ou null. */
  exclusaoAgendada: number | null;
}

export function resumir(instalacao: Instalacao, agora: number): Resumo {
  const diasRestantes = instalacao.expira_em === null
    ? null
    : Math.max(0, Math.ceil((instalacao.expira_em - agora) / DIA));
  const expirada = instalacao.expira_em !== null && agora >= instalacao.expira_em;
  let rotulo: RotuloSituacao;
  if (excluida(instalacao, agora)) rotulo = 'Excluído';
  else if (instalacao.situacao === 'REVOGADA') rotulo = 'Bloqueado';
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
    maquinaLiberada: instalacao.fingerprint_hash === null,
    exclusaoAgendada: instalacao.excluido_em !== null && instalacao.excluido_em > agora ? instalacao.excluido_em : null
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

/** Instante da exclusão: sem data, agora; com data, o fim do dia escolhido (nunca no passado). */
export function dataExclusao(data: string, agora: number): number {
  const quando = fimDoDia(data);
  if (quando === null) return agora;
  if (quando < agora) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'A data da desativação não pode estar no passado.');
  }
  return quando;
}

export const SITUACOES_FILTRO = {
  teste: 'Teste ativo',
  'teste-expirado': 'Teste expirado',
  pago: 'Pago',
  'pago-expirado': 'Pago expirado',
  bloqueado: 'Bloqueado',
  'sem-contato': 'Sem contato há mais de 24 h',
  agendada: 'Desativação agendada',
  excluido: 'Excluídos'
} as const;

export type FiltroSituacao = keyof typeof SITUACOES_FILTRO | '';

export function filtroSituacao(valor: string | null): FiltroSituacao {
  return valor !== null && Object.hasOwn(SITUACOES_FILTRO, valor) ? valor as FiltroSituacao : '';
}

const semAcentos = (texto: string): string => texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();

/** Busca por nome, e-mail ou CNPJ (com ou sem máscara) e filtro de situação; excluídos só quando pedidos. */
export function correspondeBusca(instalacao: Instalacao, resumo: Resumo, busca: string,
  situacao: FiltroSituacao): boolean {
  if ((resumo.rotulo === 'Excluído') !== (situacao === 'excluido')) return false;
  if (situacao === 'sem-contato') {
    if (!resumo.semContato) return false;
  } else if (situacao === 'agendada') {
    if (resumo.exclusaoAgendada === null) return false;
  } else if (situacao !== '' && situacao !== 'excluido' && resumo.rotulo !== SITUACOES_FILTRO[situacao]) {
    return false;
  }
  const termo = semAcentos(busca.trim());
  if (termo === '') return true;
  if (semAcentos(`${instalacao.nome_mercado ?? ''}\n${instalacao.email}`).includes(termo)) return true;
  const documento = normalizarCnpj(busca);
  return /\d/.test(documento) && instalacao.cnpj.includes(documento);
}

/** O dia ('AAAA-MM-DD') de um instante no horário de Brasília. */
export function diaBrasilia(segundos: number): string {
  return new Date((segundos - 3 * 3600) * 1000).toISOString().slice(0, 10);
}

export function somarDias(dia: string, dias: number): string {
  return new Date(Date.parse(`${dia}T00:00:00Z`) + dias * DIA * 1000).toISOString().slice(0, 10);
}

const DIAS_ACEITOS = 35;
const LOGINS_MAXIMO = 100_000;

/**
 * Contagens {"AAAA-MM-DD": n} enviadas pelo app. São estatística: o que for inválido é ignorado, sem
 * fazer a renovação da licença falhar.
 */
export function loginsInformados(valor: unknown, agora: number): Pick<UsoDiario, 'dia' | 'logins'>[] {
  if (valor === null || typeof valor !== 'object' || Array.isArray(valor)) return [];
  const hoje = diaBrasilia(agora);
  const minimo = somarDias(hoje, -DIAS_ACEITOS);
  const maximo = somarDias(hoje, 1);
  return Object.entries(valor as Record<string, unknown>).slice(0, 60).flatMap(([dia, logins]) =>
    /^\d{4}-\d{2}-\d{2}$/.test(dia) && dia >= minimo && dia <= maximo && !Number.isNaN(Date.parse(dia))
      && somarDias(dia, 0) === dia
      && typeof logins === 'number' && Number.isInteger(logins) && logins >= 1 && logins <= LOGINS_MAXIMO
      ? [{ dia, logins }] : []);
}
