import type { LogAlteracao } from '../models/change-log';
import { groupLogsByOperation } from './change-log-group.util';

describe('groupLogsByOperation', () => {
  const row = (id: number, overrides: Partial<LogAlteracao> = {}): LogAlteracao => ({
    id,
    dataHora: '2026-11-30T10:15:30',
    usuario: 'MARIA',
    tabela: 'produtos',
    codigoProduto: '7890000000001',
    descricaoProduto: 'Refrigerante 2L',
    acao: 'ENTRADA_ESTOQUE_APP',
    campo: 'ESTOQUE_ATUAL',
    valorAntigo: '1.000',
    valorNovo: '2.000',
    ...overrides
  });

  it('devolve lista vazia sem linhas', () => {
    expect(groupLogsByOperation([])).toEqual([]);
  });

  it('junta as linhas da mesma operação num só grupo, mantendo só os campos alterados', () => {
    const groups = groupLogsByOperation([
      row(3, { campo: 'DATA_VENCIMENTO', valorAntigo: null, valorNovo: '2027-03-15' }),
      row(2, { campo: 'PRECO_CUSTO', valorAntigo: '6.90', valorNovo: '7.35' }),
      row(1)
    ]);

    expect(groups.length).toBe(1);
    expect(groups[0].changes.map((change) => change.campo))
      .toEqual(['DATA_VENCIMENTO', 'PRECO_CUSTO', 'ESTOQUE_ATUAL']);
    expect(groups[0]).toEqual(jasmine.objectContaining({
      dataHora: '2026-11-30T10:15:30', codigoProduto: '7890000000001',
      descricaoProduto: 'Refrigerante 2L', acao: 'ENTRADA_ESTOQUE_APP'
    }));
  });

  it('separa operações com horários diferentes ou produtos diferentes', () => {
    const groups = groupLogsByOperation([
      row(4, { dataHora: '2026-11-30T11:00:00', acao: 'ALTERACAO_PRECO_APP', campo: 'PRECO_UNITARIO' }),
      row(3, { codigoProduto: '7890000000002', descricaoProduto: 'Suco' }),
      row(2),
      row(1, { dataHora: '2026-11-29T09:00:00' })
    ]);

    expect(groups.map((group) => group.changes.length)).toEqual([1, 1, 1, 1]);
    expect(groups.map((group) => group.codigoProduto))
      .toEqual(['7890000000001', '7890000000002', '7890000000001', '7890000000001']);
    expect(new Set(groups.map((group) => group.key)).size).toBe(4);
  });

  it('junta a operação dividida entre duas páginas ao anexar a página seguinte', () => {
    const first = groupLogsByOperation([row(5, { dataHora: '2026-11-30T12:00:00' }), row(3), row(2)]);
    expect(first.map((group) => group.changes.length)).toEqual([1, 2]);

    const all = groupLogsByOperation([row(1, { campo: 'DATA_VENCIMENTO' }),
      row(0, { dataHora: '2026-11-28T08:00:00' })], first);

    expect(all.map((group) => group.changes.length)).toEqual([1, 3, 1]);
    expect(all[1].changes.map((change) => change.id)).toEqual([3, 2, 1]);
  });

  it('não altera os grupos recebidos (imutável)', () => {
    const first = groupLogsByOperation([row(2)]);
    const snapshot = JSON.stringify(first);

    groupLogsByOperation([row(1)], first);

    expect(JSON.stringify(first)).toBe(snapshot);
  });
});
