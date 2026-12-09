/*
 * Gráficos de logins do painel. A CSP não permite scripts: as barras são HTML + CSS gerados no servidor,
 * a dica de cada barra aparece com :hover/:focus e a tabela fica num <details>.
 */
import { somarDias } from './regras';
import type { UsoDiario } from './tipos';

export const PERIODOS = {
  dia: { rotulo: 'Dia', resumo: 'últimos 30 dias', passoRotulos: 5 },
  semana: { rotulo: 'Semana', resumo: 'últimas 12 semanas', passoRotulos: 2 },
  mes: { rotulo: 'Mês', resumo: 'últimos 12 meses', passoRotulos: 2 }
} as const;

export type Periodo = keyof typeof PERIODOS;

export function lerPeriodo(valor: string | null): Periodo {
  return valor === 'semana' || valor === 'mes' ? valor : 'dia';
}

export interface Intervalo {
  /** Primeiro e último dia, 'AAAA-MM-DD', inclusivos. */
  inicio: string;
  fim: string;
  rotulo: string;
  descricao: string;
}

const diaMes = (dia: string): string => `${dia.slice(8)}/${dia.slice(5, 7)}`;

function primeiroDiaDoMes(dia: string, deslocamento: number): string {
  return new Date(Date.UTC(Number(dia.slice(0, 4)), Number(dia.slice(5, 7)) - 1 + deslocamento, 1))
    .toISOString().slice(0, 10);
}

/** Os intervalos do período, do mais antigo ao atual (semanas começam na segunda-feira). */
export function intervalos(periodo: Periodo, hoje: string): Intervalo[] {
  if (periodo === 'dia') {
    return Array.from({ length: 30 }, (_, i) => {
      const dia = somarDias(hoje, i - 29);
      return { inicio: dia, fim: dia, rotulo: diaMes(dia), descricao: `${diaMes(dia)}/${dia.slice(0, 4)}` };
    });
  }
  if (periodo === 'semana') {
    const segunda = somarDias(hoje, -((new Date(`${hoje}T00:00:00Z`).getUTCDay() + 6) % 7));
    return Array.from({ length: 12 }, (_, i) => {
      const inicio = somarDias(segunda, (i - 11) * 7);
      const fim = somarDias(inicio, 6);
      return { inicio, fim, rotulo: diaMes(inicio), descricao: `${diaMes(inicio)} a ${diaMes(fim)}` };
    });
  }
  return Array.from({ length: 12 }, (_, i) => {
    const inicio = primeiroDiaDoMes(hoje, i - 11);
    const mes = inicio.slice(5, 7);
    return {
      inicio, fim: somarDias(primeiroDiaDoMes(hoje, i - 10), -1),
      rotulo: `${mes}/${inicio.slice(2, 4)}`, descricao: `${mes}/${inicio.slice(0, 4)}`
    };
  });
}

/** Total de logins de cada intervalo; intervalo sem uso vale zero. */
export function somarPorIntervalo(faixas: Intervalo[], usos: UsoDiario[]): number[] {
  return faixas.map(({ inicio, fim }) =>
    usos.reduce((total, uso) => (uso.dia >= inicio && uso.dia <= fim ? total + uso.logins : total), 0));
}

/** Topo do eixo: número "redondo" e par (a linha do meio fica inteira), no mínimo 4. */
export function topoDoEixo(maximo: number): number {
  for (let escala = 1; ; escala *= 10) {
    for (const mantissa of [1, 2, 4, 5, 6, 8]) {
      const topo = mantissa * escala;
      if (topo >= maximo && topo >= 4 && topo % 2 === 0) return topo;
    }
  }
}

const numero = new Intl.NumberFormat('pt-BR');
export const logins = (total: number): string => `${numero.format(total)} ${total === 1 ? 'login' : 'logins'}`;

/** Colunas ao longo do tempo (série única: o título já diz o que é, sem legenda). */
export function graficoTempo(periodo: Periodo, faixas: Intervalo[], valores: number[]): string {
  const maior = Math.max(0, ...valores);
  const topo = topoDoEixo(maior);
  const passo = PERIODOS[periodo].passoRotulos;
  const posicaoDoMaior = maior === 0 ? -1 : valores.lastIndexOf(maior);
  const colunas = valores.map((valor, i) => {
    const texto = `${faixas[i].descricao}: ${logins(valor)}`;
    const altura = ((valor / topo) * 100).toFixed(2);
    const barra = valor > 0 ? '<span class="barra"></span>' : '';
    const pico = i === posicaoDoMaior ? `<span class="pico" aria-hidden="true">${numero.format(valor)}</span>` : '';
    const rotulo = (valores.length - 1 - i) % passo === 0 ? faixas[i].rotulo : '';
    return `<li class="coluna" tabindex="0" aria-label="${texto}">
<span class="area" style="--altura:${altura}%">${barra}${pico}<span class="balao" aria-hidden="true">${texto}</span></span>
<span class="eixo-x" aria-hidden="true">${rotulo}</span></li>`;
  }).join('');
  const linhas = faixas.map((faixa, i) =>
    `<tr><td>${faixa.descricao}</td><td class="numero">${numero.format(valores[i])}</td></tr>`).join('');
  return `<div class="grafico"><div class="eixo-y" aria-hidden="true"><span>${numero.format(topo)}</span>
<span>${numero.format(topo / 2)}</span><span>0</span></div>
<ol class="colunas">${colunas}</ol></div>
<details class="dados-grafico"><summary>Ver como tabela</summary>
<table><thead><tr><th>Período</th><th>Logins</th></tr></thead><tbody>${linhas}</tbody></table></details>`;
}

export interface ItemRanking {
  /** HTML já escapado. */
  nome: string;
  /** null: o mercado nunca informou uso. */
  total: number | null;
}

/** Barras horizontais por mercado, do que mais usa ao que menos usa; "sem dados" por último. */
export function graficoRanking(itens: ItemRanking[]): string {
  const maior = Math.max(1, ...itens.map((item) => item.total ?? 0));
  const linhas = [...itens].sort((a, b) => (b.total ?? -1) - (a.total ?? -1)).map(({ nome, total }) => {
    const barra = total
      ? `<span class="ranking-barra" style="width:${((total / maior) * 100).toFixed(2)}%"></span>` : '';
    const valor = total === null
      ? '<span class="ranking-valor vazio">sem dados</span>'
      : `<span class="ranking-valor">${numero.format(total)}</span>`;
    return `<li><span class="ranking-nome">${nome}</span><span class="ranking-trilho">${barra}</span>${valor}</li>`;
  });
  return `<ol class="ranking">${linhas.join('')}</ol>`;
}
