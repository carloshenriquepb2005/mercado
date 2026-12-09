import { Repositorio } from './repositorio';
import {
  cnpjValido, decidirTeste, DIA, DIAS_TESTE, emailValido, ErroNegocio, fingerprintValido,
  loginsInformados, normalizarCnpj, normalizarEmail, payloadToken, versaoApp
} from './regras';
import { assinarToken, importarChavePrivada } from './token';
import type { Env, Instalacao } from './tipos';

async function lerCorpo(request: Request): Promise<Record<string, unknown>> {
  try {
    const corpo: unknown = await request.json();
    if (corpo !== null && typeof corpo === 'object' && !Array.isArray(corpo)) {
      return corpo as Record<string, unknown>;
    }
  } catch {
    // tratado abaixo
  }
  throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'O corpo da requisição é inválido.');
}

async function emitir(env: Env, instalacao: Instalacao, fingerprint: string, agora: number): Promise<Response> {
  const chave = await importarChavePrivada(env.LICENCA_CHAVE_PRIVADA);
  const token = await assinarToken(payloadToken(instalacao, fingerprint, agora), chave);
  return Response.json({ token }, { headers: { 'Cache-Control': 'no-store' } });
}

/** POST /trial: concede (ou devolve) o período de teste desta máquina. */
export async function ativarTeste(request: Request, env: Env, agora: number): Promise<Response> {
  const corpo = await lerCorpo(request);
  const cnpj = normalizarCnpj(corpo.cnpj);
  const email = normalizarEmail(corpo.email);
  const fingerprint = corpo.fingerprintHash;
  if (!cnpjValido(cnpj)) throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Informe um CNPJ válido.');
  if (!emailValido(email)) throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Informe um e-mail válido.');
  if (!fingerprintValido(fingerprint)) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Identificação da máquina inválida.');
  }
  const versao = versaoApp(corpo.versaoApp);
  const repositorio = new Repositorio(env.DB);
  const decisao = decidirTeste(await repositorio.porMaquina(fingerprint), await repositorio.porCnpj(cnpj), cnpj);

  let instalacao: Instalacao;
  switch (decisao.acao) {
    case 'recusar':
      await repositorio.registrarEvento((await repositorio.porCnpj(cnpj))?.id ?? null, agora, 'mercado',
        decisao.code, `CNPJ ${cnpj}`);
      throw new ErroNegocio(409, decisao.code, decisao.message);
    case 'criar':
      instalacao = await repositorio.criar(cnpj, email, fingerprint, versao, agora, agora + DIAS_TESTE * DIA);
      await repositorio.registrarEvento(instalacao.id, agora, 'mercado', 'TESTE_INICIADO', email);
      break;
    case 'vincular':
      instalacao = await repositorio.atualizar(decisao.instalacao.id,
        { fingerprint_hash: fingerprint, fingerprint_anterior: null, versao_app: versao, ultimo_contato: agora });
      await repositorio.registrarEvento(instalacao.id, agora, 'mercado', 'MAQUINA_VINCULADA');
      break;
    case 'restaurar':
      instalacao = await repositorio.atualizar(decisao.instalacao.id, { versao_app: versao, ultimo_contato: agora });
      await repositorio.registrarEvento(instalacao.id, agora, 'mercado', 'LICENCA_RESTAURADA');
      break;
  }
  return emitir(env, instalacao, fingerprint, agora);
}

/** POST /renovar: sinal de vida do mercado, contagem de logins e entrega das mudanças feitas no painel. */
export async function renovar(request: Request, env: Env, agora: number): Promise<Response> {
  const corpo = await lerCorpo(request);
  const fingerprint = corpo.fingerprintHash;
  if (!fingerprintValido(fingerprint)) {
    throw new ErroNegocio(400, 'DADOS_INVALIDOS', 'Identificação da máquina inválida.');
  }
  const repositorio = new Repositorio(env.DB);
  const encontrada = await repositorio.porMaquina(fingerprint);
  if (!encontrada) {
    throw new ErroNegocio(404, 'NAO_ENCONTRADA',
      'Esta máquina não tem licença ativada. Ative a licença novamente.');
  }
  const instalacao = await repositorio.atualizar(encontrada.id,
    { versao_app: versaoApp(corpo.versaoApp) ?? encontrada.versao_app, ultimo_contato: agora });
  try {
    await repositorio.registrarUso(instalacao.id, loginsInformados(corpo.logins, agora));
  } catch (exception) {
    // A estatística nunca impede a licença de ser renovada.
    console.error('Falha ao registrar o uso', exception);
  }
  return emitir(env, instalacao, fingerprint, agora);
}
