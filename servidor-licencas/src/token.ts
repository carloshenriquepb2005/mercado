const codificador = new TextEncoder();

export function base64Url(bytes: Uint8Array): string {
  let binario = '';
  for (const byte of bytes) binario += String.fromCharCode(byte);
  return btoa(binario).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export function base64ParaBytes(valor: string): Uint8Array {
  const normal = valor.replace(/-/g, '+').replace(/_/g, '/');
  const binario = atob(normal + '='.repeat((4 - (normal.length % 4)) % 4));
  return Uint8Array.from(binario, (caractere) => caractere.charCodeAt(0));
}

let cache: { base64: string; chave: Promise<CryptoKey> } | null = null;

export function importarChavePrivada(base64: string): Promise<CryptoKey> {
  if (cache?.base64 !== base64) {
    cache = {
      base64,
      chave: crypto.subtle.importKey('pkcs8', base64ParaBytes(base64.trim()), { name: 'Ed25519' }, false, ['sign'])
    };
  }
  return cache.chave;
}

/** base64url(payload) + "." + base64url(Ed25519(ASCII da primeira parte)). */
export async function assinarToken(payload: string, chave: CryptoKey): Promise<string> {
  const parte = base64Url(codificador.encode(payload));
  const assinatura = await crypto.subtle.sign('Ed25519', chave, codificador.encode(parte));
  return `${parte}.${base64Url(new Uint8Array(assinatura))}`;
}
