import type { AcaoLog, LogAlteracao } from '../models/change-log';

/** Uma operação do usuário: todas as linhas do mesmo produto gravadas no mesmo instante. */
export interface LogGroup {
  key: string;
  dataHora: string;
  codigoProduto: string;
  descricaoProduto: string;
  acao: AcaoLog;
  /** Somente os campos que mudaram na operação. */
  changes: readonly LogAlteracao[];
}

function keyOf(row: LogAlteracao): string {
  return `${row.dataHora}|${row.codigoProduto}`;
}

/**
 * Agrupa linhas consecutivas da mesma operação (mesmo `dataHora` e `codigoProduto`). A API devolve as linhas
 * ordenadas por data e ID, então as de uma operação chegam juntas. Ao receber a página seguinte, passe os grupos
 * já carregados em `previous`: se uma operação ficou dividida entre duas páginas, as linhas são juntadas.
 */
export function groupLogsByOperation(
  rows: readonly LogAlteracao[],
  previous: readonly LogGroup[] = []
): LogGroup[] {
  const groups: LogGroup[] = [...previous];
  for (const row of rows) {
    const last = groups[groups.length - 1];
    if (last && last.key === keyOf(row)) {
      groups[groups.length - 1] = { ...last, changes: [...last.changes, row] };
    } else {
      groups.push({
        key: keyOf(row),
        dataHora: row.dataHora,
        codigoProduto: row.codigoProduto,
        descricaoProduto: row.descricaoProduto,
        acao: row.acao,
        changes: [row]
      });
    }
  }
  return groups;
}
