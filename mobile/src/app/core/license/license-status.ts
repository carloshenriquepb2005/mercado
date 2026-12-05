export type LicenseSituation =
  | 'ATIVA'
  | 'NAO_ATIVADA'
  | 'EXPIRADA'
  | 'REVOGADA'
  | 'RENOVACAO_PENDENTE'
  | 'RELOGIO_INCONSISTENTE'
  | 'INVALIDA';

export interface LicenseStatus {
  situacao: LicenseSituation;
  ativa: boolean;
  tipo: 'TESTE' | 'PAGA' | null;
  cnpj: string | null;
  expiraEm: string | null;
  diasRestantes: number | null;
  validoAte: string | null;
  mensagem: string;
}

export interface TrialActivation {
  cnpj: string;
  email: string;
  administrador: { username: string; password: string };
}

/** Aviso de fim do teste a partir de 7 dias restantes. */
export function trialEndingSoon(status: LicenseStatus | null): boolean {
  return status !== null && status.ativa && status.tipo === 'TESTE'
    && status.diasRestantes !== null && status.diasRestantes <= 7;
}
