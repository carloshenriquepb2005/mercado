export interface Env {
  DB: D1Database;
  /** Chave privada Ed25519 (PKCS#8 DER em base64). Somente como secret: `wrangler secret put`. */
  LICENCA_CHAVE_PRIVADA: string;
  /** Domínio do time no Zero Trust, ex.: "meutime.cloudflareaccess.com". */
  ACCESS_TEAM_DOMAIN: string;
  /** "Application Audience (AUD) Tag" da aplicação do Access que protege /painel. */
  ACCESS_AUD: string;
}

export type Tipo = 'TESTE' | 'PAGA';
export type Situacao = 'ATIVA' | 'REVOGADA';

export interface Instalacao {
  id: number;
  cnpj: string;
  fingerprint_hash: string | null;
  /** Máquina desvinculada pela liberação de troca, enquanto a liberação pode ser revertida. */
  fingerprint_anterior: string | null;
  email: string;
  nome_mercado: string | null;
  tipo: Tipo;
  situacao: Situacao;
  inicio_teste: number;
  expira_em: number | null;
  versao_app: string | null;
  ultimo_contato: number | null;
  criado_em: number;
  /** Soft delete: no passado, excluído; no futuro, desativação agendada. */
  excluido_em: number | null;
}

export interface UsoDiario {
  instalacao_id: number;
  /** 'AAAA-MM-DD' no horário de Brasília. */
  dia: string;
  logins: number;
}

export interface Evento {
  id: number;
  instalacao_id: number | null;
  data_hora: number;
  autor: string;
  acao: string;
  detalhe: string | null;
}
