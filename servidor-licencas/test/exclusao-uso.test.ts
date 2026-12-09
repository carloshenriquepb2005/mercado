import { describe, expect, it } from 'vitest';
import { graficoRanking, graficoTempo, intervalos, lerPeriodo, somarPorIntervalo, topoDoEixo } from '../src/graficos';
import {
  correspondeBusca, dataExclusao, diaBrasilia, excluida, filtroSituacao, loginsInformados, payloadToken, resumir
} from '../src/regras';
import { Repositorio } from '../src/repositorio';
import type { Instalacao } from '../src/tipos';
import { AGORA, cnpj, DIA, ENV, fp, payload, post } from './apoio';

// AGORA = 2026-12-03T12:00:00Z, uma quinta-feira.
const BASE: Instalacao = {
  id: 1, cnpj: '11222333000181', fingerprint_hash: 'f'.repeat(64), fingerprint_anterior: null, email: 'dono@loja.com',
  nome_mercado: 'Mercado São José', tipo: 'TESTE', situacao: 'ATIVA', inicio_teste: AGORA, expira_em: AGORA + 30 * DIA,
  versao_app: '1.0.0', ultimo_contato: AGORA, criado_em: AGORA, excluido_em: null
};
const campos = (instalacao: Instalacao): string[] => payloadToken(instalacao, 'fp', AGORA).split('|');

describe('exclusão (soft delete) nas regras', () => {
  it('bloqueia o token de um mercado excluído', () => {
    const excluido = { ...BASE, excluido_em: AGORA };
    expect(excluida(excluido, AGORA)).toBe(true);
    expect(campos(excluido)[3]).toBe('REVOGADA');
    expect(resumir(excluido, AGORA)).toMatchObject({ rotulo: 'Excluído', classe: 'erro', exclusaoAgendada: null });
  });

  it('com desativação agendada, o token continua ativo mas não vale além da data', () => {
    const em2dias = { ...BASE, excluido_em: AGORA + 2 * DIA };
    expect(campos(em2dias)[3]).toBe('ATIVA');
    expect(campos(em2dias)[5]).toBe(String(AGORA + 30 * DIA));
    expect(campos(em2dias)[7]).toBe(String(AGORA + 2 * DIA));
    expect(resumir(em2dias, AGORA)).toMatchObject({ rotulo: 'Teste ativo', exclusaoAgendada: AGORA + 2 * DIA });
    expect(campos({ ...BASE, excluido_em: AGORA + 20 * DIA })[7]).toBe(String(AGORA + 7 * DIA));
  });

  it('calcula o instante da exclusão', () => {
    expect(dataExclusao('', AGORA)).toBe(AGORA);
    expect(dataExclusao('2026-12-03', AGORA)).toBe(Date.parse('2026-12-03T23:59:59-03:00') / 1000);
    expect(() => dataExclusao('2026-12-02', AGORA)).toThrow('não pode estar no passado');
    expect(() => dataExclusao('amanhã', AGORA)).toThrow('Informe uma data válida.');
  });
});

describe('busca de mercados', () => {
  const casa = (busca: string, situacao = filtroSituacao(null), instalacao = BASE): boolean =>
    correspondeBusca(instalacao, resumir(instalacao, AGORA), busca, situacao);

  it('procura por nome sem acentos, e-mail e CNPJ com ou sem máscara', () => {
    for (const busca of ['', 'sao jose', 'SÃO', 'dono@', '11.222.333/0001-81', '222333']) {
      expect(casa(busca), busca).toBe(true);
    }
    expect(casa('padaria')).toBe(false);
    expect(casa('999')).toBe(false);
  });

  it('filtra por situação e só mostra excluídos quando pedidos', () => {
    expect(casa('', 'teste')).toBe(true);
    expect(casa('', 'pago')).toBe(false);
    expect(casa('', 'sem-contato')).toBe(false);
    expect(casa('', 'agendada')).toBe(false);
    expect(casa('', 'agendada', { ...BASE, excluido_em: AGORA + DIA })).toBe(true);
    const excluido = { ...BASE, excluido_em: AGORA - 1 };
    expect(casa('', '', excluido)).toBe(false);
    expect(casa('jose', 'excluido', excluido)).toBe(true);
    expect(casa('', 'excluido')).toBe(false);
    expect(filtroSituacao('excluido')).toBe('excluido');
    expect(filtroSituacao('constructor')).toBe('');
  });
});

describe('contagem de logins', () => {
  it('aceita somente dias recentes e quantidades inteiras positivas', () => {
    expect(diaBrasilia(Date.parse('2026-12-04T02:00:00Z') / 1000)).toBe('2026-12-03');
    expect(loginsInformados({
      '2026-12-03': 4, '2026-12-04': 1, '2026-10-29': 2, '2026-10-28': 2, '2026-12-05': 2, '2026-11-31': 3,
      '2026-12-02': 0, '2026-12-01': 1.5, '2026-11-30': '3', '2026-11-29': 100_001, texto: 1
    }, AGORA)).toEqual([
      { dia: '2026-12-03', logins: 4 }, { dia: '2026-12-04', logins: 1 }, { dia: '2026-10-29', logins: 2 }
    ]);
    for (const invalido of [undefined, null, 3, 'x', [1, 2]]) expect(loginsInformados(invalido, AGORA)).toEqual([]);
  });

  it('agrupa por dia, semana (segunda a domingo) e mês, preenchendo o que não teve uso', () => {
    const usos = [
      { instalacao_id: 1, dia: '2026-11-29', logins: 2 }, { instalacao_id: 1, dia: '2026-11-30', logins: 3 },
      { instalacao_id: 2, dia: '2026-12-03', logins: 5 }
    ];
    const dias = intervalos('dia', '2026-12-03');
    expect(dias).toHaveLength(30);
    expect(dias[0].inicio).toBe('2026-11-04');
    expect(somarPorIntervalo(dias, usos).slice(-5)).toEqual([2, 3, 0, 0, 5]);

    const semanas = intervalos('semana', '2026-12-03');
    expect(semanas).toHaveLength(12);
    expect(semanas[11]).toMatchObject({ inicio: '2026-11-30', fim: '2026-12-06', rotulo: '30/11' });
    expect(somarPorIntervalo(semanas, usos).slice(-2)).toEqual([2, 8]);

    const meses = intervalos('mes', '2026-12-03');
    expect(meses).toHaveLength(12);
    expect(meses[0]).toMatchObject({ inicio: '2026-01-01', fim: '2026-01-31', rotulo: '01/26' });
    expect(somarPorIntervalo(meses, usos).slice(-2)).toEqual([5, 5]);

    expect(lerPeriodo('mes')).toBe('mes');
    expect(lerPeriodo('ano')).toBe('dia');
  });

  it('desenha as colunas e o ranking sem scripts', () => {
    expect([0, 3, 5, 9, 11, 37, 90].map(topoDoEixo)).toEqual([4, 4, 6, 10, 20, 40, 100]);
    const faixas = intervalos('dia', '2026-12-03');
    const html = graficoTempo('dia', faixas, faixas.map((_, i) => (i === 29 ? 1 : 0)));
    expect(html).toContain('03/12/2026: 1 login');
    expect(html).toContain('style="--altura:25.00%"');
    expect(html.match(/class="barra"/g)).toHaveLength(1);
    expect(html).toContain('Ver como tabela');
    expect(html).not.toContain('<script');

    const ranking = graficoRanking([{ nome: 'B', total: null }, { nome: 'C', total: 2 }, { nome: 'A', total: 8 }]);
    expect(ranking.indexOf('>A<')).toBeLessThan(ranking.indexOf('>C<'));
    expect(ranking.indexOf('>C<')).toBeLessThan(ranking.indexOf('>B<'));
    expect(ranking).toContain('width:25.00%');
    expect(ranking).toContain('sem dados');
  });
});

describe('POST /renovar com logins e exclusão', () => {
  async function ativar(base: string, marca: string): Promise<number> {
    const documento = cnpj(base);
    await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp(marca) });
    return (await new Repositorio(ENV.DB).porCnpj(documento))!.id;
  }

  it('guarda o maior total de cada dia, sem depender da ordem dos reenvios', async () => {
    const id = await ativar('800000000001', 'a');
    const repositorio = new Repositorio(ENV.DB);
    await post('/renovar', { fingerprintHash: fp('a'), logins: { '2026-12-02': 3, '2026-12-03': 2 } });
    await post('/renovar', { fingerprintHash: fp('a'), logins: { '2026-12-02': 1, '2026-12-03': 5 } });
    const usos = await repositorio.usoDesde('2026-12-01', id);
    expect(usos.sort((a, b) => a.dia.localeCompare(b.dia)).map((u) => [u.dia, u.logins]))
      .toEqual([['2026-12-02', 3], ['2026-12-03', 5]]);
    expect((await repositorio.instalacoesComUso()).has(id)).toBe(true);
  });

  it('renova mesmo com contagem inválida', async () => {
    await ativar('800000000002', 'b');
    const resposta = await post('/renovar', { fingerprintHash: fp('b'), logins: 'muitos' });
    expect(resposta.status).toBe(200);
  });

  it('devolve token bloqueado ao mercado excluído, sem dar um novo teste', async () => {
    const id = await ativar('800000000003', 'c');
    await new Repositorio(ENV.DB).atualizar(id, { excluido_em: AGORA });
    const renovada = await (await post('/renovar', { fingerprintHash: fp('c') })).json<{ token: string }>();
    expect(payload(renovada.token)[3]).toBe('REVOGADA');
    const reativada = await (await post('/trial',
      { cnpj: cnpj('800000000003'), email: 'a@b.com', fingerprintHash: fp('c') }, AGORA + DIA))
      .json<{ token: string }>();
    expect(payload(reativada.token).slice(3, 6)).toEqual(['REVOGADA', String(AGORA), String(AGORA + 30 * DIA)]);
  });
});
