import { AccessNaoConfigurado, usuarioDoAccess } from './access';
import { ativarTeste, renovar } from './api';
import {
  executarAcaoPainel, imagemMarca, paginaConfirmarExclusao, paginaConfirmarLiberacao, paginaDetalhe, paginaLista
} from './painel';
import { ErroNegocio } from './regras';
import type { Env } from './tipos';

function erro(status: number, code: string, message: string): Response {
  return Response.json({ code, message }, { status, headers: { 'Cache-Control': 'no-store' } });
}

async function painel(request: Request, env: Env, url: URL, agora: number): Promise<Response> {
  let autor: string | null;
  try {
    autor = await usuarioDoAccess(request, env, agora);
  } catch (exception) {
    if (exception instanceof AccessNaoConfigurado) {
      return new Response('Painel desativado: configure ACCESS_TEAM_DOMAIN e ACCESS_AUD.', { status: 503 });
    }
    throw exception;
  }
  if (!autor) return new Response('Acesso negado.', { status: 403 });

  const caminho = url.pathname.replace(/\/+$/, '') || '/painel';
  if (request.method === 'GET' && caminho === '/painel') return paginaLista(env, agora, url.searchParams);
  const marca = /^\/painel\/marca\/([a-z]+\.png)$/.exec(caminho);
  if (request.method === 'GET' && marca) return imagemMarca(marca[1]);
  const detalhe = /^\/painel\/instalacao\/(\d+)$/.exec(caminho);
  if (request.method === 'GET' && detalhe) {
    return paginaDetalhe(env, Number(detalhe[1]), agora, undefined, url.searchParams);
  }
  const confirmarLiberacao = /^\/painel\/instalacao\/(\d+)\/liberar-maquina$/.exec(caminho);
  if (request.method === 'GET' && confirmarLiberacao) {
    return paginaConfirmarLiberacao(env, Number(confirmarLiberacao[1]), agora);
  }
  const confirmarExclusao = /^\/painel\/instalacao\/(\d+)\/excluir$/.exec(caminho);
  if (request.method === 'GET' && confirmarExclusao) {
    return paginaConfirmarExclusao(env, Number(confirmarExclusao[1]), agora);
  }
  const acao = /^\/painel\/instalacao\/(\d+)\/([a-z-]+)$/.exec(caminho);
  if (request.method === 'POST' && acao) {
    // Proteção contra CSRF: os formulários do painel só são aceitos vindos do próprio painel.
    if (request.headers.get('Origin') !== url.origin) return new Response('Origem inválida.', { status: 403 });
    return executarAcaoPainel(request, env, Number(acao[1]), acao[2], autor, agora);
  }
  return new Response('Página não encontrada.', { status: 404 });
}

export async function tratar(request: Request, env: Env, agora = Math.floor(Date.now() / 1000)): Promise<Response> {
  const url = new URL(request.url);
  try {
    if (url.pathname === '/trial' && request.method === 'POST') return await ativarTeste(request, env, agora);
    if (url.pathname === '/renovar' && request.method === 'POST') return await renovar(request, env, agora);
    if (url.pathname === '/painel' || url.pathname.startsWith('/painel/')) {
      return await painel(request, env, url, agora);
    }
    return erro(404, 'NAO_ENCONTRADO', 'Rota não encontrada.');
  } catch (exception) {
    if (exception instanceof ErroNegocio) return erro(exception.status, exception.code, exception.message);
    console.error('Erro inesperado', exception);
    return erro(500, 'ERRO_INTERNO', 'Ocorreu um erro inesperado.');
  }
}

export default {
  fetch: (request, env) => tratar(request, env)
} satisfies ExportedHandler<Env>;
