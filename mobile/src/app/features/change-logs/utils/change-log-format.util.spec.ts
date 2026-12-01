import { ACTION_LABELS, formatLogDateTime, formatLogField, formatLogValue } from './change-log-format.util';

// O Intl do pt-BR separa "R$" do número com um espaço sem quebra (código 160); normaliza para comparar.
const NO_BREAK_SPACE = new RegExp(String.fromCharCode(160), 'g');
const plain = (text: string): string => text.replace(NO_BREAK_SPACE, ' ');

describe('change-log-format.util', () => {
  it('traduz as ações e os campos conhecidos e mantém os desconhecidos', () => {
    expect(ACTION_LABELS.ALTERACAO_PRECO_APP).toBe('Alteração de preço');
    expect(ACTION_LABELS.ENTRADA_ESTOQUE_APP).toBe('Entrada no estoque');
    expect(formatLogField('PRECO_UNITARIO')).toBe('Preço de venda');
    expect(formatLogField('PRECO_CUSTO')).toBe('Preço de custo');
    expect(formatLogField('ESTOQUE_ATUAL')).toBe('Estoque');
    expect(formatLogField('DATA_VENCIMENTO')).toBe('Vencimento');
    expect(formatLogField('OUTRO')).toBe('OUTRO');
  });

  it('formata preços em reais e estoque com três casas', () => {
    expect(plain(formatLogValue('PRECO_UNITARIO', '9.50'))).toBe('R$ 9,50');
    expect(plain(formatLogValue('PRECO_CUSTO', '1234.5'))).toBe('R$ 1.234,50');
    expect(formatLogValue('ESTOQUE_ATUAL', '31.000')).toBe('31,000');
    expect(formatLogValue('ESTOQUE_ATUAL', '1234.5')).toBe('1.234,500');
  });

  it('formata a data de vencimento em dd/MM/yyyy', () => {
    expect(formatLogValue('DATA_VENCIMENTO', '2027-03-15')).toBe('15/03/2027');
  });

  it('mostra traço para valor ausente e devolve o texto original quando não reconhece o formato', () => {
    expect(formatLogValue('PRECO_UNITARIO', null)).toBe('—');
    expect(formatLogValue('PRECO_UNITARIO', '')).toBe('—');
    expect(formatLogValue('PRECO_UNITARIO', 'abc')).toBe('abc');
    expect(formatLogValue('DATA_VENCIMENTO', 'amanhã')).toBe('amanhã');
    expect(formatLogValue('OUTRO', 'texto')).toBe('texto');
  });

  it('formata data e hora sem deslocamento de fuso', () => {
    expect(formatLogDateTime('2026-11-30T10:15:30')).toBe('30/11/2026 10:15:30');
    expect(formatLogDateTime('2026-11-30T23:59')).toBe('30/11/2026 23:59:00');
    expect(formatLogDateTime('2026-11-30T00:00:05.123')).toBe('30/11/2026 00:00:05');
  });

  it('devolve o texto original quando a data não está no formato esperado', () => {
    expect(formatLogDateTime('ontem')).toBe('ontem');
  });
});
