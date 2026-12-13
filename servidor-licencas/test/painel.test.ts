import { afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { limparCacheAccess } from '../src/access';
import { tratar } from '../src/index';
import { escapar } from '../src/painel';
import { Repositorio } from '../src/repositorio';
import { base64Url } from '../src/token';
import { AGORA, cnpj, DIA, ENV, fp, post } from './apoio';

const ORIGEM = 'https://licencas.test';
let chaves: CryptoKeyPair;
let jwkPublica: JsonWebKey;

async function jwt(conteudo: Record<string, unknown>, cabecalho: Record<string, unknown> = { alg: 'RS256', kid: 'k1' },
  chave = chaves.privateKey): Promise<string> {
  const codificar = (valor: unknown): string => base64Url(new TextEncoder().encode(JSON.stringify(valor)));
  const dados = `${codificar(cabecalho)}.${codificar(conteudo)}`;
  const assinatura = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', chave, new TextEncoder().encode(dados));
  return `${dados}.${base64Url(new Uint8Array(assinatura))}`;
}

const valido = (): Promise<string> => jwt({
  aud: ['aud-de-teste'], iss: 'https://teste.cloudflareaccess.com', exp: AGORA + 3600, email: 'dono@exemplo.com'
});

async function painel(caminho: string, init: RequestInit & { token?: string | null } = {}): Promise<Response> {
  const headers = new Headers(init.headers);
  const token = init.token === undefined ? await valido() : init.token;
  if (token) headers.set('Cf-Access-Jwt-Assertion', token);
  return tratar(new Request(`${ORIGEM}${caminho}`, { ...init, headers, redirect: 'manual' }), ENV, AGORA);
}

function formulario(campos: Record<string, string> = {}, origem = ORIGEM): RequestInit {
  return { method: 'POST', body: new URLSearchParams(campos), headers: { Origin: origem } };
}

async function instalar(base: string, marca: string): Promise<number> {
  const documento = cnpj(base);
  await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp(marca), versaoApp: '1.0.0' });
  return (await new Repositorio(ENV.DB).porCnpj(documento))!.id;
}

beforeAll(async () => {
  chaves = await crypto.subtle.generateKey({
    name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256'
  }, true, ['sign', 'verify']) as CryptoKeyPair;
  jwkPublica = await crypto.subtle.exportKey('jwk', chaves.publicKey) as JsonWebKey;
});

beforeEach(() => {
  limparCacheAccess();
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (entrada) => {
    expect(String(entrada)).toBe('https://teste.cloudflareaccess.com/cdn-cgi/access/certs');
    return Response.json({ keys: [{ ...jwkPublica, kid: 'k1' }] });
  });
});

afterEach(() => vi.restoreAllMocks());

describe('proteção do painel pelo Cloudflare Access', () => {
  it('aceita o JWT válido do Access e guarda as chaves em cache', async () => {
    expect((await painel('/painel')).status).toBe(200);
    expect((await painel('/painel/')).status).toBe(200);
    expect(fetch).toHaveBeenCalledTimes(1);
  });

  it('recusa requisição sem JWT ou com JWT inválido', async () => {
    const outraChave = await crypto.subtle.generateKey({
      name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256'
    }, true, ['sign', 'verify']) as CryptoKeyPair;
    const base = { aud: 'aud-de-teste', iss: 'https://teste.cloudflareaccess.com', exp: AGORA + 60 };
    for (const token of [null, 'a.b', 'x.y.z',
      await jwt({ ...base, aud: 'outra' }), await jwt({ ...base, iss: 'https://outro.cloudflareaccess.com' }),
      await jwt({ ...base, exp: AGORA }), await jwt({ ...base, exp: undefined }),
      await jwt(base, { alg: 'HS256', kid: 'k1' }), await jwt(base, { alg: 'RS256', kid: 'desconhecida' }),
      await jwt(base, { alg: 'RS256', kid: 'k1' }, outraChave.privateKey)]) {
      expect((await painel('/painel', { token })).status, String(token)).toBe(403);
    }
  });

  it('aceita aud em texto e usa "desconhecido" sem e-mail', async () => {
    const id = await instalar('400000000001', 'd');
    const token = await jwt({ aud: 'aud-de-teste', iss: 'https://teste.cloudflareaccess.com', exp: AGORA + 60 });
    await painel(`/painel/instalacao/${id}/bloquear`, { ...formulario(), token });
    expect((await new Repositorio(ENV.DB).eventos(id))[0]).toMatchObject({ acao: 'BLOQUEADA', autor: 'desconhecido' });
  });

  it('fica fechado sem configuração do Access e quando as chaves não podem ser obtidas', async () => {
    const semAccess = { ...ENV, ACCESS_AUD: '' };
    const resposta = await tratar(new Request(`${ORIGEM}/painel`), semAccess, AGORA);
    expect(resposta.status).toBe(503);

    vi.mocked(fetch).mockResolvedValue(new Response('erro', { status: 500 }));
    expect((await painel('/painel')).status).toBe(403);
  });
});

describe('páginas do painel', () => {
  it('lista os mercados com situação, prazo e contato', async () => {
    const id = await instalar('500000000001', 'e');
    await new Repositorio(ENV.DB).atualizar(id, { nome_mercado: 'Mercado <Bom> Preço', ultimo_contato: AGORA - 2 * DIA });
    const resposta = await painel('/painel');
    const html = await resposta.text();
    expect(resposta.headers.get('Content-Type')).toContain('text/html');
    expect(resposta.headers.get('Content-Security-Policy')).toContain("default-src 'none'");
    expect(html).toContain('Mercado &#60;Bom&#62; Preço');
    expect(html).toContain(`/painel/instalacao/${id}`);
    expect(html).toContain('Teste ativo');
    expect(html).toContain('30 dias');
    expect(html).toContain('class="sem-contato">há 2 dias');
  });

  it('exibe a marca SisBac no cabeçalho e serve a logo só pelo painel protegido', async () => {
    const resposta = await painel('/painel');
    const html = await resposta.text();
    expect(resposta.headers.get('Content-Security-Policy')).toContain("img-src 'self'");
    expect(resposta.headers.get('Content-Security-Policy')).not.toContain('script-src');
    expect(html).toContain('src="/painel/marca/simbolo.png"');
    expect(html).toContain('src="/painel/marca/nome.png" alt="SisBac"');
    expect(html).toContain('<link rel="icon" type="image/png" href="/painel/marca/simbolo.png">');
    expect(html).not.toContain('<script');

    for (const arquivo of ['simbolo.png', 'nome.png']) {
      const imagem = await painel(`/painel/marca/${arquivo}`);
      expect(imagem.status).toBe(200);
      expect(imagem.headers.get('Content-Type')).toBe('image/png');
      expect(imagem.headers.get('Cache-Control')).toBe('private, max-age=86400');
      const bytes = new Uint8Array(await imagem.arrayBuffer());
      expect([...bytes.slice(0, 8)]).toEqual([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
    }
    expect((await painel('/painel/marca/outra.png')).status).toBe(404);
    expect((await painel('/painel/marca/constructor.png')).status).toBe(404);
    expect((await painel('/painel/marca/simbolo.png', { token: null })).status).toBe(403);
  });

  it('mostra o detalhe com ações e histórico', async () => {
    const id = await instalar('500000000002', 'f');
    const html = await (await painel(`/painel/instalacao/${id}`)).text();
    expect(html).toContain('Estender prazo');
    expect(html).toContain('Bloquear licença');
    expect(html).toContain('Teste iniciado');
    expect((await painel('/painel/instalacao/999999')).status).toBe(404);
    expect((await painel('/painel/outra')).status).toBe(404);
  });
});

describe('ações do painel', () => {
  it('estende, converte em paga, bloqueia, desbloqueia, renomeia e libera a máquina', async () => {
    const id = await instalar('600000000001', 'b');
    const repositorio = new Repositorio(ENV.DB);
    const acao = (nome: string, campos: Record<string, string> = {}): Promise<Response> =>
      painel(`/painel/instalacao/${id}/${nome}`, formulario(campos));

    const estender = await acao('estender', { dias: '10' });
    expect(estender.status).toBe(303);
    expect(estender.headers.get('Location')).toBe(`${ORIGEM}/painel/instalacao/${id}`);
    expect((await repositorio.porId(id))!.expira_em).toBe(AGORA + 40 * DIA);

    await acao('pagar', { expiraEm: '' });
    expect(await repositorio.porId(id)).toMatchObject({ tipo: 'PAGA', expira_em: null });
    await acao('pagar', { expiraEm: '2027-12-31' });
    expect((await repositorio.porId(id))!.expira_em).toBe(Date.parse('2027-12-31T23:59:59-03:00') / 1000);

    await acao('bloquear');
    expect((await repositorio.porId(id))!.situacao).toBe('REVOGADA');
    expect(await (await painel(`/painel/instalacao/${id}`)).text()).toContain('Desbloquear');
    await acao('desbloquear');
    expect((await repositorio.porId(id))!.situacao).toBe('ATIVA');

    await acao('nome', { nome: '  Mercado Central  ' });
    expect((await repositorio.porId(id))!.nome_mercado).toBe('Mercado Central');
    await acao('nome', { nome: '' });
    expect((await repositorio.porId(id))!.nome_mercado).toBeNull();

    await acao('liberar-maquina', { confirmar: 'sim' });
    expect(await repositorio.porId(id)).toMatchObject({ fingerprint_hash: null, fingerprint_anterior: fp('b') });

    expect((await repositorio.eventos(id)).map((evento) => evento.acao)).toEqual(['MAQUINA_LIBERADA',
      'NOME_ALTERADO', 'NOME_ALTERADO', 'DESBLOQUEADA', 'BLOQUEADA', 'LICENCA_PAGA', 'LICENCA_PAGA',
      'TESTE_ESTENDIDO', 'TESTE_INICIADO']);
    expect((await repositorio.eventos(id))[1].autor).toBe('dono@exemplo.com');
  });

  it('gerencia o teste grátis: define o término (também a partir de paga) e reinicia', async () => {
    const id = await instalar('600000000004', '4');
    const repositorio = new Repositorio(ENV.DB);
    const acao = (nome: string, campos: Record<string, string> = {}): Promise<Response> =>
      painel(`/painel/instalacao/${id}/${nome}`, formulario(campos));

    await acao('pagar', { expiraEm: '' });
    expect((await acao('teste', { expiraEm: '2027-01-31' })).status).toBe(303);
    expect(await repositorio.porId(id)).toMatchObject({
      tipo: 'TESTE', expira_em: Date.parse('2027-01-31T23:59:59-03:00') / 1000
    });
    const semData = await acao('teste', { expiraEm: '' });
    expect(semData.status).toBe(400);
    expect(await semData.text()).toContain('Informe até quando vale o teste.');

    await repositorio.atualizar(id, { tipo: 'PAGA', inicio_teste: AGORA - 90 * DIA });
    await acao('reiniciar-teste');
    expect(await repositorio.porId(id)).toMatchObject({ tipo: 'TESTE', inicio_teste: AGORA, expira_em: AGORA + 30 * DIA });
    expect((await repositorio.eventos(id)).slice(0, 2).map((evento) => evento.acao))
      .toEqual(['TESTE_REINICIADO', 'TESTE_DEFINIDO']);
    const html = await (await painel(`/painel/instalacao/${id}`)).text();
    expect(html).toContain('Definir teste até');
    expect(html).toContain('Teste grátis reiniciado');
  });

  it('mostra o erro de validação na própria página', async () => {
    const id = await instalar('600000000002', '2');
    const resposta = await painel(`/painel/instalacao/${id}/estender`, formulario({ dias: '0' }));
    expect(resposta.status).toBe(400);
    expect(await resposta.text()).toContain('Informe de 1 a 365 dias.');
  });

  it('recusa origem externa (CSRF), ação desconhecida e instalação inexistente', async () => {
    const id = await instalar('600000000003', '3');
    expect((await painel(`/painel/instalacao/${id}/bloquear`, formulario({}, 'https://malicioso.test'))).status)
      .toBe(403);
    expect((await new Repositorio(ENV.DB).porId(id))!.situacao).toBe('ATIVA');
    expect((await painel(`/painel/instalacao/${id}/apagar`, formulario())).status).toBe(404);
    expect((await painel('/painel/instalacao/999999/bloquear', formulario())).status).toBe(404);
  });
});

describe('troca de máquina', () => {
  it('pede confirmação com as consequências antes de liberar', async () => {
    const id = await instalar('700000000001', '5');
    const repositorio = new Repositorio(ENV.DB);
    expect(await (await painel(`/painel/instalacao/${id}`)).text())
      .toContain(`href="/painel/instalacao/${id}/liberar-maquina"`);

    const confirmacao = await painel(`/painel/instalacao/${id}/liberar-maquina`);
    const html = await confirmacao.text();
    expect(confirmacao.status).toBe(200);
    expect(html).toContain('Liberar a troca de máquina?');
    expect(html).toContain('desvinculado');
    expect(html).toContain('próxima ativação com este CNPJ');
    expect(html).toContain('name="confirmar" value="sim"');

    const semConfirmar = await painel(`/painel/instalacao/${id}/liberar-maquina`, formulario());
    expect(semConfirmar.status).toBe(400);
    expect(await semConfirmar.text()).toContain('Confirme a liberação');
    expect((await repositorio.porId(id))!.fingerprint_hash).toBe(fp('5'));
    expect((await painel('/painel/instalacao/999999/liberar-maquina')).status).toBe(404);
  });

  it('não libera duas vezes e reverte para a máquina anterior', async () => {
    const id = await instalar('700000000002', '6');
    const repositorio = new Repositorio(ENV.DB);
    const acao = (nome: string, campos: Record<string, string> = {}): Promise<Response> =>
      painel(`/painel/instalacao/${id}/${nome}`, formulario(campos));

    await acao('liberar-maquina', { confirmar: 'sim' });
    const segunda = await acao('liberar-maquina', { confirmar: 'sim' });
    expect(segunda.status).toBe(400);
    expect(await segunda.text()).toContain('já está liberada');
    expect((await repositorio.porId(id))!.fingerprint_anterior).toBe(fp('6'));
    expect(await (await painel(`/painel/instalacao/${id}/liberar-maquina`)).text()).toContain('já está liberada');
    expect(await (await painel(`/painel/instalacao/${id}`)).text()).toContain('Reverter liberação');

    expect((await acao('reverter-liberacao')).status).toBe(303);
    expect(await repositorio.porId(id)).toMatchObject({ fingerprint_hash: fp('6'), fingerprint_anterior: null });
    expect((await repositorio.eventos(id))[0].acao).toBe('LIBERACAO_REVERTIDA');
    const deNovo = await acao('reverter-liberacao');
    expect(deNovo.status).toBe(400);
    expect(await deNovo.text()).toContain('não está liberada');
  });

  it('a vinculação de uma máquina nova encerra a possibilidade de reverter', async () => {
    const id = await instalar('700000000003', '7');
    const repositorio = new Repositorio(ENV.DB);
    await painel(`/painel/instalacao/${id}/liberar-maquina`, formulario({ confirmar: 'sim' }));
    const documento = (await repositorio.porId(id))!.cnpj;
    expect((await post('/trial', { cnpj: documento, email: 'a@b.com', fingerprintHash: fp('8') })).status).toBe(200);
    expect(await repositorio.porId(id)).toMatchObject({ fingerprint_hash: fp('8'), fingerprint_anterior: null });
    expect((await painel(`/painel/instalacao/${id}/reverter-liberacao`, formulario())).status).toBe(400);
  });

  it('não reverte quando o computador anterior passou a outro mercado ou não foi registrado', async () => {
    const id = await instalar('700000000004', '9');
    const repositorio = new Repositorio(ENV.DB);
    await painel(`/painel/instalacao/${id}/liberar-maquina`, formulario({ confirmar: 'sim' }));
    await instalar('700000000005', '9');
    const outroMercado = await painel(`/painel/instalacao/${id}/reverter-liberacao`, formulario());
    expect(outroMercado.status).toBe(400);
    expect(await outroMercado.text()).toContain('vinculado a outro mercado');

    await repositorio.atualizar(id, { fingerprint_anterior: null });
    expect(await (await painel(`/painel/instalacao/${id}`)).text()).toContain('Não há computador anterior registrado');
  });
});

describe('histórico do mercado', () => {
  async function comEventos(base: string, marca: string, quantidade: number): Promise<number> {
    const id = await instalar(base, marca);
    const repositorio = new Repositorio(ENV.DB);
    for (let i = 1; i <= quantidade; i++) {
      await repositorio.registrarEvento(id, AGORA + i * DIA, 'dono@exemplo.com', 'NOME_ALTERADO', `nome ${i}`);
    }
    return id;
  }

  it('pagina de 20 em 20, do mais recente ao mais antigo', async () => {
    const id = await comEventos('800000000001', 'a', 24); // + "Teste iniciado" = 25 eventos
    const primeira = await (await painel(`/painel/instalacao/${id}`)).text();
    expect(primeira).toContain('Página 1 de 2 · 25 eventos');
    expect(primeira).toContain('nome 24');
    expect(primeira).not.toContain('· nome 4\n');
    expect(primeira).toContain(`href="/painel/instalacao/${id}?pagina=2#historico"`);

    const segunda = await (await painel(`/painel/instalacao/${id}?pagina=2`)).text();
    expect(segunda).toContain('Página 2 de 2');
    expect(segunda).toContain('· nome 1\n');
    expect(segunda).toContain('Teste iniciado');
    expect(segunda).toContain(`href="/painel/instalacao/${id}#historico">← Mais recentes`);

    expect(await (await painel(`/painel/instalacao/${id}?pagina=99`)).text()).toContain('Página 2 de 2');
  });

  it('filtra por período e mantém o filtro na paginação', async () => {
    const id = await comEventos('800000000002', 'c', 30);
    // AGORA = 03/12/2026 09:00 em Brasília: os eventos caem de 04/12/2026 a 02/01/2027, um por dia.
    const html = await (await painel(`/painel/instalacao/${id}?de=2026-12-10&ate=2026-12-12`)).text();
    expect(html).toContain('Página 1 de 1 · 3 eventos');
    expect(html).toContain('· nome 7\n');
    expect(html).toContain('· nome 9\n');
    expect(html).not.toContain('· nome 10\n');
    expect(html).toContain('value="2026-12-10"');
    expect(html).toContain('Limpar filtro');

    const longo = await (await painel(`/painel/instalacao/${id}?de=2026-12-01`)).text();
    expect(longo).toContain(`href="/painel/instalacao/${id}?de=2026-12-01&#38;pagina=2#historico"`);

    expect(await (await painel(`/painel/instalacao/${id}?de=2030-01-01`)).text()).toContain('Nenhum evento no período.');
    const invertido = await (await painel(`/painel/instalacao/${id}?de=2027-01-02&ate=2027-01-01`)).text();
    expect(invertido).toContain('Filtro do histórico: A data inicial não pode ser posterior à final.');
    expect(invertido).toContain('Página 1 de 2 · 31 eventos');
  });
});

describe('escapar', () => {
  it('neutraliza HTML', () => {
    expect(escapar(`<script>"x" & 'y'</script>`)).toBe('&#60;script&#62;&#34;x&#34; &#38; &#39;y&#39;&#60;/script&#62;');
    expect(escapar(null)).toBe('');
  });
});

describe('exclusão de mercados', () => {
  const excluir = (id: number, campos: Record<string, string> = { confirmar: 'sim' }): Promise<Response> =>
    painel(`/painel/instalacao/${id}/excluir`, formulario(campos));

  it('pede confirmação, exclui, esconde da lista e restaura', async () => {
    const id = await instalar('910000000001', 'c1');
    const repositorio = new Repositorio(ENV.DB);
    await repositorio.atualizar(id, { nome_mercado: 'Mercado Excluível' });
    expect(await (await painel(`/painel/instalacao/${id}`)).text())
      .toContain(`href="/painel/instalacao/${id}/excluir"`);
    expect(await (await painel(`/painel/instalacao/${id}/excluir`)).text()).toContain('Confirmar exclusão');

    expect((await excluir(id, {})).status).toBe(400);
    expect((await repositorio.porId(id))!.excluido_em).toBeNull();

    expect((await excluir(id)).status).toBe(303);
    expect((await repositorio.porId(id))!.excluido_em).toBe(AGORA);
    expect(await (await painel('/painel')).text()).not.toContain('Mercado Excluível');
    expect(await (await painel('/painel?situacao=excluido')).text()).toContain('Mercado Excluível');

    const detalhe = await (await painel(`/painel/instalacao/${id}`)).text();
    expect(detalhe).toContain('Restaurar mercado');
    expect(detalhe).not.toContain('Estender prazo');
    const recusada = await painel(`/painel/instalacao/${id}/pagar`, formulario({ expiraEm: '' }));
    expect(recusada.status).toBe(400);
    expect(await recusada.text()).toContain('Restaure o mercado antes');
    for (const caminho of ['excluir', 'liberar-maquina']) {
      expect(await (await painel(`/painel/instalacao/${id}/${caminho}`)).text()).toContain('class="aviso erro"');
    }

    expect((await painel(`/painel/instalacao/${id}/restaurar`, formulario())).status).toBe(303);
    expect((await repositorio.porId(id))!.excluido_em).toBeNull();
    expect((await painel(`/painel/instalacao/${id}/restaurar`, formulario())).status).toBe(400);
    expect((await repositorio.eventos(id)).map((e) => e.acao))
      .toEqual(['CADASTRO_RESTAURADO', 'EXCLUIDA', 'TESTE_INICIADO']);
  });

  it('agenda a desativação e permite cancelar', async () => {
    const id = await instalar('910000000002', 'c2');
    const repositorio = new Repositorio(ENV.DB);
    const passado = await excluir(id, { confirmar: 'sim', quando: '2026-12-01' });
    expect(passado.status).toBe(400);
    expect(await passado.text()).toContain('não pode estar no passado');

    expect((await excluir(id, { confirmar: 'sim', quando: '2026-12-20' })).status).toBe(303);
    expect((await repositorio.porId(id))!.excluido_em).toBe(Date.parse('2026-12-20T23:59:59-03:00') / 1000);
    const detalhe = await (await painel(`/painel/instalacao/${id}`)).text();
    expect(detalhe).toContain('Desativa em 20/12/2026');
    expect(detalhe).toContain('Cancelar agendamento');
    expect(detalhe).toContain('Estender prazo');
    expect(await (await painel('/painel?situacao=agendada')).text()).toContain(`/painel/instalacao/${id}`);

    await painel(`/painel/instalacao/${id}/restaurar`, formulario());
    expect((await repositorio.porId(id))!.excluido_em).toBeNull();
    expect((await repositorio.eventos(id)).slice(0, 2).map((e) => e.acao))
      .toEqual(['EXCLUSAO_CANCELADA', 'EXCLUSAO_AGENDADA']);
  });

  it('recusa exclusão vinda de outra origem', async () => {
    const id = await instalar('910000000003', 'c3');
    const resposta = await painel(`/painel/instalacao/${id}/excluir`,
      formulario({ confirmar: 'sim' }, 'https://malicioso.test'));
    expect(resposta.status).toBe(403);
    expect((await new Repositorio(ENV.DB).porId(id))!.excluido_em).toBeNull();
  });
});

describe('versão sem contagem de logins', () => {
  it('avisa na lista e no detalhe quando o app é anterior à contagem; versão nova mostra só "sem dados"', async () => {
    const antigo = await instalar('930000000001', 'd1');
    const novo = await instalar('930000000002', 'd2');
    await new Repositorio(ENV.DB).atualizar(novo, { versao_app: '1.1.0' });

    const lista = await (await painel('/painel')).text();
    expect(lista).toContain('Esta versão do app não conta logins');
    expect((lista.match(/Esta versão do app não conta logins/g) ?? []).length).toBe(
      (lista.match(/<td class="numero suave">1.0.0/g) ?? []).length);

    const detalheAntigo = await (await painel(`/painel/instalacao/${antigo}`)).text();
    expect(detalheAntigo).toContain('Versão sem contagem de logins');
    const detalheNovo = await (await painel(`/painel/instalacao/${novo}`)).text();
    expect(detalheNovo).not.toContain('Versão sem contagem de logins');
    expect(detalheNovo).toContain('Sem dados: o app deste mercado ainda não enviou nenhum login.');
  });
});

describe('busca e gráficos', () => {
  it('filtra a tabela e o ranking pela busca e preserva os filtros nos links', async () => {
    const padaria = await instalar('920000000001', 'c4');
    const acougue = await instalar('920000000002', 'c5');
    const repositorio = new Repositorio(ENV.DB);
    await repositorio.atualizar(padaria, { nome_mercado: 'Padaria Central' });
    await repositorio.atualizar(acougue, { nome_mercado: 'Açougue Norte' });
    await repositorio.registrarUso(padaria, [{ dia: '2026-12-03', logins: 7 }]);

    const todos = await (await painel('/painel')).text();
    expect(todos).toContain('Logins · últimos 30 dias');
    expect(todos).toContain('<strong>7 logins</strong>em todos os mercados');
    expect(todos).toContain('sem dados');
    expect(todos).not.toContain('<script');

    const html = await (await painel('/painel?q=acougue&periodo=mes')).text();
    expect(html).toContain('Açougue Norte');
    expect(html).not.toContain('Padaria Central');
    expect(html).toContain('<strong>0 logins</strong>nos mercados da busca');
    expect(html).toContain('Logins · últimos 12 meses');
    expect(html).toContain('href="/painel?q=acougue&#38;periodo=semana#uso"');
    expect(html).toContain('<input type="hidden" name="periodo" value="mes">');

    expect(await (await painel('/painel?q=%3Cinexistente%3E')).text()).toContain('Nenhum mercado encontrado.');
  });

  it('mostra o gráfico do mercado no detalhe', async () => {
    const id = await instalar('920000000003', 'c6');
    await new Repositorio(ENV.DB).atualizar(id, { versao_app: '1.1.0' });
    expect(await (await painel(`/painel/instalacao/${id}`)).text()).toContain('ainda não enviou nenhum login');
    await new Repositorio(ENV.DB).registrarUso(id, [{ dia: '2026-12-02', logins: 3 }]);
    const html = await (await painel(`/painel/instalacao/${id}?periodo=semana&de=2026-12-01`)).text();
    expect(html).toContain('Logins · últimas 12 semanas');
    expect(html).toContain('<strong>3 logins</strong>no período');
    expect(html).toContain('30/11 a 06/12: 3 logins');
    expect(html).toContain(`href="/painel/instalacao/${id}?de=2026-12-01#uso"`);
    expect(html).toContain('<input type="hidden" name="periodo" value="semana">');
  });
});
