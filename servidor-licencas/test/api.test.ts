import { describe, expect, it } from 'vitest';
import { tratar } from '../src/index';
import { Repositorio } from '../src/repositorio';
import { assinarToken, importarChavePrivada } from '../src/token';
import { AGORA, cnpj, DIA, ENV, fp, payload, post } from './apoio';

describe('contrato do token com o backend Java', () => {
  it('gera exatamente o token fixado em LicencaServiceContratoTest.java', async () => {
    // Ed25519 é determinístico: a mesma chave e o mesmo payload produzem sempre o mesmo token.
    const chave = await importarChavePrivada(ENV.LICENCA_CHAVE_PRIVADA);
    const token = await assinarToken(
      `v1|11222333000181|TESTE|ATIVA|1796299200|1798891200|1796299200|1796904000|${'a'.repeat(64)}`, chave);
    expect(token).toBe('djF8MTEyMjIzMzMwMDAxODF8VEVTVEV8QVRJVkF8MTc5NjI5OTIwMHwxNzk4ODkxMjAwfDE3OTYyOTkyMDB8MTc5'
      + 'NjkwNDAwMHxhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFh'
      + '.1-uJ0OJhKPxegD1wk5rOURleIe01TmsrFnRf87mtG1JzOohewo0vnT7bp1CkOPg9bqkUMYMNjwLTwrLMS9eOBA');
  });
});

describe('POST /trial', () => {
  it('concede 30 dias de teste e devolve um token assinado', async () => {
    const resposta = await post('/trial', {
      cnpj: '11.222.333/0001-81', email: 'Contato@Mercado.com', fingerprintHash: fp('1'), versaoApp: '1.0.0'
    });
    expect(resposta.status).toBe(200);
    expect(resposta.headers.get('Cache-Control')).toBe('no-store');
    const { token } = await resposta.json<{ token: string }>();
    expect(payload(token)).toEqual(['v1', '11222333000181', 'TESTE', 'ATIVA', String(AGORA),
      String(AGORA + 30 * DIA), String(AGORA), String(AGORA + 7 * DIA), fp('1')]);

    const salva = await new Repositorio(ENV.DB).porCnpj('11222333000181');
    expect(salva).toMatchObject({ email: 'contato@mercado.com', versao_app: '1.0.0', ultimo_contato: AGORA });
    expect((await new Repositorio(ENV.DB).eventos(salva!.id)).map((e) => e.acao)).toEqual(['TESTE_INICIADO']);
  });

  it('devolve o mesmo período ao reativar na mesma máquina com o mesmo CNPJ', async () => {
    const corpo = { cnpj: cnpj('100000000001'), email: 'a@b.com', fingerprintHash: fp('2') };
    await post('/trial', corpo);
    const { token } = await (await post('/trial', corpo, AGORA + 10 * DIA)).json<{ token: string }>();
    const campos = payload(token);
    expect(campos[4]).toBe(String(AGORA));
    expect(campos[5]).toBe(String(AGORA + 30 * DIA));
    expect(campos[6]).toBe(String(AGORA + 10 * DIA));
  });

  it('recusa um segundo teste para o mesmo CNPJ em outra máquina', async () => {
    const documento = cnpj('100000000002');
    await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp('3') });
    const resposta = await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp('4') });
    expect(resposta.status).toBe(409);
    expect(await resposta.json()).toMatchObject({ code: 'TESTE_JA_UTILIZADO' });
  });

  it('recusa um segundo teste na mesma máquina com outro CNPJ', async () => {
    await post('/trial', { cnpj: cnpj('100000000003'), email: 'a@b.com', fingerprintHash: fp('5') });
    const resposta = await post('/trial', { cnpj: cnpj('100000000004'), email: 'a@b.com', fingerprintHash: fp('5') });
    expect(resposta.status).toBe(409);
    expect(await resposta.json()).toMatchObject({ code: 'MAQUINA_JA_UTILIZADA' });
  });

  it('vincula a nova máquina quando o painel liberou a troca, mantendo o prazo', async () => {
    const documento = cnpj('100000000005');
    await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp('6') });
    const repositorio = new Repositorio(ENV.DB);
    const instalacao = (await repositorio.porCnpj(documento))!;
    await repositorio.atualizar(instalacao.id, { fingerprint_hash: null });

    const resposta = await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp('7') },
      AGORA + 5 * DIA);
    expect(resposta.status).toBe(200);
    expect(payload((await resposta.json<{ token: string }>()).token)[5]).toBe(String(AGORA + 30 * DIA));
    expect((await repositorio.porId(instalacao.id))!.fingerprint_hash).toBe(fp('7'));
  });

  it('valida os dados recebidos', async () => {
    const casos: [unknown, string][] = [
      [{ cnpj: '123', email: 'a@b.com', fingerprintHash: fp('8') }, 'Informe um CNPJ válido.'],
      [{ cnpj: cnpj('100000000006'), email: 'x', fingerprintHash: fp('8') }, 'Informe um e-mail válido.'],
      [{ cnpj: cnpj('100000000006'), email: 'a@b.com', fingerprintHash: 'curto' }, 'Identificação da máquina inválida.'],
      [[1, 2], 'O corpo da requisição é inválido.']
    ];
    for (const [corpo, mensagem] of casos) {
      const resposta = await post('/trial', corpo);
      expect(resposta.status).toBe(400);
      expect(await resposta.json()).toEqual({ code: 'DADOS_INVALIDOS', message: mensagem });
    }
    const textoInvalido = await tratar(new Request('https://licencas.test/trial', { method: 'POST', body: '{' }),
      ENV, AGORA);
    expect(textoInvalido.status).toBe(400);
  });
});

describe('POST /renovar', () => {
  it('registra o contato e devolve um token com as mudanças do painel', async () => {
    const documento = cnpj('200000000001');
    await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp('9'), versaoApp: '1.0.0' });
    const repositorio = new Repositorio(ENV.DB);
    const instalacao = (await repositorio.porCnpj(documento))!;
    await repositorio.atualizar(instalacao.id, { tipo: 'PAGA', expira_em: null, situacao: 'REVOGADA' });

    const resposta = await post('/renovar', { fingerprintHash: fp('9'), versaoApp: '1.1.0' }, AGORA + DIA);
    expect(resposta.status).toBe(200);
    const campos = payload((await resposta.json<{ token: string }>()).token);
    expect(campos.slice(2, 4)).toEqual(['PAGA', 'REVOGADA']);
    expect(campos[5]).toBe('');
    expect(campos[7]).toBe(String(AGORA + 8 * DIA));
    expect(await repositorio.porId(instalacao.id)).toMatchObject({ versao_app: '1.1.0', ultimo_contato: AGORA + DIA });

    await post('/renovar', { fingerprintHash: fp('9') }, AGORA + 2 * DIA);
    expect((await repositorio.porId(instalacao.id))!.versao_app).toBe('1.1.0');
  });

  it('informa máquina sem licença e valida o corpo', async () => {
    const naoEncontrada = await post('/renovar', { fingerprintHash: fp('0') });
    expect(naoEncontrada.status).toBe(404);
    expect(await naoEncontrada.json()).toMatchObject({ code: 'NAO_ENCONTRADA' });
    expect((await post('/renovar', { fingerprintHash: 'x' })).status).toBe(400);
  });
});

describe('roteamento', () => {
  it('responde 404 para rotas desconhecidas e métodos errados', async () => {
    expect((await tratar(new Request('https://licencas.test/'), ENV, AGORA)).status).toBe(404);
    expect((await tratar(new Request('https://licencas.test/trial'), ENV, AGORA)).status).toBe(404);
  });

  it('não expõe detalhes de erros inesperados', async () => {
    const semChave = { ...ENV, LICENCA_CHAVE_PRIVADA: 'invalida' };
    const resposta = await tratar(new Request('https://licencas.test/trial', {
      method: 'POST', body: JSON.stringify({ cnpj: cnpj('300000000001'), email: 'a@b.com', fingerprintHash: fp('c') })
    }), semChave, AGORA);
    expect(resposta.status).toBe(500);
    expect(await resposta.json()).toEqual({ code: 'ERRO_INTERNO', message: 'Ocorreu um erro inesperado.' });
  });
});
