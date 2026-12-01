export type AcaoLog = 'ALTERACAO_PRECO_APP' | 'ENTRADA_ESTOQUE_APP';

export interface LogAlteracao {
  id: number;
  /** ISO local sem fuso, ex.: 2026-11-30T10:15:30. */
  dataHora: string;
  usuario: string;
  tabela: string;
  codigoProduto: string;
  descricaoProduto: string;
  acao: AcaoLog;
  campo: string;
  valorAntigo: string | null;
  valorNovo: string | null;
}

export interface PaginaLogs {
  itens: LogAlteracao[];
  /** Começa em 0. */
  pagina: number;
  tamanho: number;
  totalElementos: number;
  totalPaginas: number;
}

export interface FiltroLogs {
  /** Texto livre procurado (parcial) no usuário, no código do produto e na descrição do produto. */
  busca?: string;
  acao?: AcaoLog;
  /** Formato yyyy-MM-dd. */
  dataInicial?: string;
  /** Formato HH:mm; só vale junto com a data inicial. Sem hora, começa às 00:00. */
  horaInicial?: string;
  /** Formato yyyy-MM-dd; o dia final é inclusivo. */
  dataFinal?: string;
  /** Formato HH:mm, inclusivo; só vale junto com a data final. Sem hora, vai até o fim do dia. */
  horaFinal?: string;
  pagina: number;
  tamanho: number;
}
