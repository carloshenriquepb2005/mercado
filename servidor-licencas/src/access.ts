import { base64ParaBytes } from './token';
import type { Env } from './tipos';

interface ChavePublicaAccess extends JsonWebKey {
  kid: string;
}

const decodificador = new TextDecoder();
const CACHE_CHAVES_SEGUNDOS = 3600;
let cacheChaves: { dominio: string; ate: number; chaves: ChavePublicaAccess[] } | null = null;

export class AccessNaoConfigurado extends Error {}

export function limparCacheAccess(): void {
  cacheChaves = null;
}

async function chavesDoTime(dominio: string, agora: number): Promise<ChavePublicaAccess[]> {
  if (cacheChaves?.dominio === dominio && cacheChaves.ate > agora) return cacheChaves.chaves;
  const resposta = await fetch(`https://${dominio}/cdn-cgi/access/certs`);
  if (!resposta.ok) throw new Error('Não foi possível obter as chaves do Cloudflare Access.');
  const { keys } = await resposta.json<{ keys: ChavePublicaAccess[] }>();
  cacheChaves = { dominio, ate: agora + CACHE_CHAVES_SEGUNDOS, chaves: keys };
  return keys;
}

function json<T>(parte: string): T {
  return JSON.parse(decodificador.decode(base64ParaBytes(parte))) as T;
}

/**
 * Confere o JWT que o Cloudflare Access injeta em Cf-Access-Jwt-Assertion (segunda camada, além da
 * política do Access). Devolve o e-mail autenticado, ou null se o token faltar ou for inválido.
 * Sem ACCESS_TEAM_DOMAIN/ACCESS_AUD o painel fica fechado.
 */
export async function usuarioDoAccess(request: Request, env: Env, agora: number): Promise<string | null> {
  if (!env.ACCESS_TEAM_DOMAIN || !env.ACCESS_AUD) throw new AccessNaoConfigurado();
  const jwt = request.headers.get('Cf-Access-Jwt-Assertion');
  const partes = jwt?.split('.') ?? [];
  if (partes.length !== 3) return null;
  try {
    const cabecalho = json<{ alg?: string; kid?: string }>(partes[0]);
    const conteudo = json<{ aud?: string | string[]; exp?: number; iss?: string; email?: string }>(partes[1]);
    const audiencias = Array.isArray(conteudo.aud) ? conteudo.aud : [conteudo.aud];
    if (cabecalho.alg !== 'RS256' || conteudo.iss !== `https://${env.ACCESS_TEAM_DOMAIN}`
      || !audiencias.includes(env.ACCESS_AUD) || typeof conteudo.exp !== 'number' || conteudo.exp <= agora) {
      return null;
    }
    const jwk = (await chavesDoTime(env.ACCESS_TEAM_DOMAIN, agora)).find((chave) => chave.kid === cabecalho.kid);
    if (!jwk) return null;
    const chave = await crypto.subtle.importKey('jwk', jwk, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
      false, ['verify']);
    const valido = await crypto.subtle.verify('RSASSA-PKCS1-v1_5', chave, base64ParaBytes(partes[2]),
      new TextEncoder().encode(`${partes[0]}.${partes[1]}`));
    return valido ? (conteudo.email ?? 'desconhecido') : null;
  } catch {
    return null;
  }
}
