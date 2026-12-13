import { describe, expect, it } from 'vitest';
import {
  cnpjValido, decidirTeste, emailValido, ErroNegocio, estenderAte, filtroHistorico, fimDoDia, fingerprintValido,
  formatarCnpj, inicioDoDia, liberarMaquina, normalizarCnpj, normalizarEmail, payloadToken, reiniciarTeste, resumir,
  reverterLiberacao, terminoTeste, versaoApp, compararVersoes, versaoSemContagemLogins, VERSAO_COM_CONTAGEM_LOGINS
} from '../src/regras';
import type { Instalacao } from '../src/tipos';
import { AGORA, DIA } from './apoio';

const BASE: Instalacao = {
  id: 1, cnpj: '11222333000181', fingerprint_hash: 'f'.repeat(64), fingerprint_anterior: null, email: 'a@b.com',
  nome_mercado: null,
  tipo: 'TESTE', situacao: 'ATIVA', inicio_teste: AGORA, expira_em: AGORA + 30 * DIA, versao_app: '1.0.0',
  ultimo_contato: AGORA, criado_em: AGORA, excluido_em: null
};

describe('CNPJ e e-mail', () => {
  it('aceita CNPJ numérico e alfanumérico, com ou sem máscara', () => {
    expect(normalizarCnpj('11.222.333/0001-81')).toBe('11222333000181');
    expect(cnpjValido('11222333000181')).toBe(true);
    expect(cnpjValido(normalizarCnpj('12.abc.345/01de-35'))).toBe(true);
    for (const invalido of ['', '11222333000182', '00000000000000', '12ABC34501DE36', '1122233300018']) {
      expect(cnpjValido(invalido)).toBe(false);
    }
    expect(normalizarCnpj(123)).toBe('');
    expect(formatarCnpj('12ABC34501DE35')).toBe('12.ABC.345/01DE-35');
    expect(formatarCnpj('curto')).toBe('curto');
  });

  it('valida e-mail, fingerprint e versão', () => {
    expect(normalizarEmail('  A@B.COM ')).toBe('a@b.com');
    expect(normalizarEmail(null)).toBe('');
    expect(emailValido('a@b.com')).toBe(true);
    expect(emailValido('a@b')).toBe(false);
    expect(fingerprintValido('a'.repeat(64))).toBe(true);
    expect(fingerprintValido('A'.repeat(64))).toBe(false);
    expect(fingerprintValido(undefined)).toBe(false);
    expect(versaoApp(' 1.0.0 ')).toBe('1.0.0');
    expect(versaoApp('')).toBeNull();
    expect(versaoApp('x'.repeat(40))).toHaveLength(32);
  });
});

describe('decidirTeste', () => {
  it('cria quando CNPJ e máquina são novos', () => {
    expect(decidirTeste(null, null, BASE.cnpj)).toEqual({ acao: 'criar' });
  });

  it('restaura o mesmo período para a mesma máquina e o mesmo CNPJ', () => {
    expect(decidirTeste(BASE, BASE, BASE.cnpj)).toEqual({ acao: 'restaurar', instalacao: BASE });
  });

  it('recusa máquina já usada por outro CNPJ', () => {
    expect(decidirTeste(BASE, null, '12ABC34501DE35')).toMatchObject({ acao: 'recusar', code: 'MAQUINA_JA_UTILIZADA' });
  });

  it('recusa CNPJ já usado em outra máquina, a menos que a troca tenha sido liberada', () => {
    expect(decidirTeste(null, BASE, BASE.cnpj)).toMatchObject({ acao: 'recusar', code: 'TESTE_JA_UTILIZADO' });
    const liberada = { ...BASE, fingerprint_hash: null };
    expect(decidirTeste(null, liberada, BASE.cnpj)).toEqual({ acao: 'vincular', instalacao: liberada });
  });
});

describe('payloadToken', () => {
  it('segue o contrato v1 lido pelo backend Java', () => {
    expect(payloadToken(BASE, 'fp', AGORA).split('|')).toEqual(['v1', BASE.cnpj, 'TESTE', 'ATIVA',
      String(AGORA), String(AGORA + 30 * DIA), String(AGORA), String(AGORA + 7 * DIA), 'fp']);
    expect(payloadToken({ ...BASE, tipo: 'PAGA', expira_em: null }, 'fp', AGORA).split('|')[5]).toBe('');
  });
});

describe('resumir', () => {
  it('classifica teste, pago, expirado e bloqueado', () => {
    expect(resumir(BASE, AGORA)).toMatchObject({ rotulo: 'Teste ativo', classe: 'ok', diasRestantes: 30, semContato: false });
    expect(resumir(BASE, AGORA + 25 * DIA)).toMatchObject({ rotulo: 'Teste ativo', classe: 'alerta', diasRestantes: 5 });
    expect(resumir(BASE, AGORA + 31 * DIA)).toMatchObject({ rotulo: 'Teste expirado', classe: 'erro', diasRestantes: 0 });
    expect(resumir({ ...BASE, tipo: 'PAGA', expira_em: null }, AGORA)).toMatchObject({ rotulo: 'Pago', classe: 'ok', diasRestantes: null });
    expect(resumir({ ...BASE, tipo: 'PAGA' }, AGORA + 31 * DIA)).toMatchObject({ rotulo: 'Pago expirado', classe: 'erro' });
    expect(resumir({ ...BASE, situacao: 'REVOGADA' }, AGORA)).toMatchObject({ rotulo: 'Bloqueado', classe: 'erro' });
  });

  it('marca falta de contato depois de 24 horas e máquina liberada', () => {
    expect(resumir(BASE, AGORA + 24 * 3600).semContato).toBe(false);
    expect(resumir(BASE, AGORA + 24 * 3600 + 1).semContato).toBe(true);
    expect(resumir({ ...BASE, ultimo_contato: null, fingerprint_hash: null }, AGORA))
      .toMatchObject({ semContato: true, maquinaLiberada: true });
  });
});

describe('estenderAte e fimDoDia', () => {
  it('estende a partir do término ou de agora, o que for mais tarde', () => {
    expect(estenderAte(BASE, 10, AGORA)).toBe(AGORA + 40 * DIA);
    expect(estenderAte(BASE, 10, AGORA + 50 * DIA)).toBe(AGORA + 60 * DIA);
  });

  it('recusa quantidade inválida ou licença sem término', () => {
    for (const dias of [0, 366, 1.5, Number.NaN]) {
      expect(() => estenderAte(BASE, dias, AGORA)).toThrow(ErroNegocio);
    }
    expect(() => estenderAte({ ...BASE, expira_em: null }, 10, AGORA)).toThrow('não tem data de término');
  });

  it('converte a data para o fim do dia em Brasília', () => {
    expect(fimDoDia('2027-01-31')).toBe(Date.parse('2027-02-01T02:59:59Z') / 1000);
    expect(fimDoDia('')).toBeNull();
    expect(() => fimDoDia('31/01/2027')).toThrow(ErroNegocio);
    expect(() => fimDoDia('2027-13-45')).toThrow(ErroNegocio);
    expect(() => fimDoDia('2027-02-30')).toThrow('Informe uma data válida.');
    expect(inicioDoDia('2027-01-31')).toBe(Date.parse('2027-01-31T03:00:00Z') / 1000);
  });
});

describe('versão do app', () => {
  it('compara numericamente, não como texto', () => {
    expect(compararVersoes('1.0.0', '1.1.0')).toBe(-1);
    expect(compararVersoes('1.10.0', '1.9.0')).toBe(1);
    expect(compararVersoes('2', '2.0.0')).toBe(0);
    expect(compararVersoes('v1.1.0-SNAPSHOT', '1.1.0')).toBe(0);
  });

  it('não decide quando o texto não é versão', () => {
    expect(compararVersoes(null, '1.1.0')).toBeNull();
    expect(compararVersoes('abc', '1.1.0')).toBeNull();
    expect(compararVersoes('1.0.0', 'abc')).toBeNull();
  });

  it('só avisa versões anteriores à que conta logins', () => {
    expect(versaoSemContagemLogins('1.0.0')).toBe(true);
    expect(versaoSemContagemLogins(VERSAO_COM_CONTAGEM_LOGINS)).toBe(false);
    expect(versaoSemContagemLogins('1.2.0')).toBe(false);
    expect(versaoSemContagemLogins(null)).toBe(false);
  });
});

describe('teste grátis', () => {
  it('define o término do teste no fim do dia e exige a data', () => {
    expect(terminoTeste('2027-01-31')).toBe(Date.parse('2027-02-01T02:59:59Z') / 1000);
    expect(() => terminoTeste('')).toThrow('Informe até quando vale o teste.');
  });

  it('reinicia um período completo a partir de agora', () => {
    expect(reiniciarTeste(AGORA)).toEqual({ tipo: 'TESTE', inicio_teste: AGORA, expira_em: AGORA + 30 * DIA });
  });
});

describe('liberação da troca de máquina', () => {
  const liberada: Instalacao = { ...BASE, fingerprint_hash: null, fingerprint_anterior: BASE.fingerprint_hash };

  it('guarda a máquina atual e não libera duas vezes', () => {
    expect(liberarMaquina(BASE)).toEqual({ fingerprint_hash: null, fingerprint_anterior: BASE.fingerprint_hash });
    expect(() => liberarMaquina(liberada)).toThrow('já está liberada');
  });

  it('reverte para a máquina anterior quando ela não pertence a outro mercado', () => {
    expect(reverterLiberacao(liberada, null)).toEqual({ fingerprint_hash: BASE.fingerprint_hash, fingerprint_anterior: null });
    expect(() => reverterLiberacao(BASE, null)).toThrow('não está liberada');
    expect(() => reverterLiberacao({ ...liberada, fingerprint_anterior: null }, null))
      .toThrow('Não há máquina anterior registrada');
    expect(() => reverterLiberacao(liberada, { ...BASE, id: 2 })).toThrow('vinculado a outro mercado');
  });
});

describe('filtroHistorico', () => {
  const filtro = (consulta: string) => filtroHistorico(new URLSearchParams(consulta));

  it('lê datas de início e fim em Brasília e a página', () => {
    expect(filtro('de=2027-01-01&ate=2027-01-31&pagina=3')).toEqual({
      deTexto: '2027-01-01', ateTexto: '2027-01-31', pagina: 3,
      de: Date.parse('2027-01-01T03:00:00Z') / 1000, ate: Date.parse('2027-02-01T02:59:59Z') / 1000
    });
    expect(filtro('')).toEqual({ deTexto: '', ateTexto: '', de: null, ate: null, pagina: 1 });
    for (const pagina of ['0', '-1', '1.5', 'abc']) expect(filtro(`pagina=${pagina}`).pagina).toBe(1);
  });

  it('recusa data inválida ou período invertido', () => {
    expect(() => filtro('de=31/01/2027')).toThrow(ErroNegocio);
    expect(() => filtro('de=2027-02-01&ate=2027-01-31')).toThrow('posterior à final');
  });
});
