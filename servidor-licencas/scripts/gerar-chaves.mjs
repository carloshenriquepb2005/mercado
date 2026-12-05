// Gera o par de chaves Ed25519 que assina as licenças.
//
// - A chave PRIVADA é gravada FORA do repositório (padrão: ~/.precificacao-licencas/) e nunca é
//   exibida. Ela vai para o secret do Worker: veja o README.
// - A chave PÚBLICA é exibida para ser colada em LicencaConfiguration.java (backend).
//
// Uso: node scripts/gerar-chaves.mjs [pasta-destino]
// O script se recusa a sobrescrever uma chave existente: trocar a chave invalida todas as licenças
// já emitidas.
import { generateKeyPairSync } from 'node:crypto';
import { existsSync, mkdirSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join, resolve } from 'node:path';

const pasta = resolve(process.argv[2] ?? join(homedir(), '.precificacao-licencas'));
const arquivoPrivada = join(pasta, 'chave-privada-ed25519.txt');
const arquivoPublica = join(pasta, 'chave-publica-ed25519.txt');

if (existsSync(arquivoPrivada)) {
  console.error(`Já existe uma chave privada em ${arquivoPrivada}. Nada foi alterado.`);
  process.exit(1);
}

const { publicKey, privateKey } = generateKeyPairSync('ed25519');
const privada = privateKey.export({ type: 'pkcs8', format: 'der' }).toString('base64');
const publica = publicKey.export({ type: 'spki', format: 'der' }).toString('base64');

mkdirSync(pasta, { recursive: true });
writeFileSync(arquivoPrivada, privada + '\n', { mode: 0o600 });
writeFileSync(arquivoPublica, publica + '\n');

console.log(`Chave privada gravada em: ${arquivoPrivada}`);
console.log('Guarde uma cópia offline (pendrive). Ela NÃO deve ir para o repositório.');
console.log('');
console.log('Chave pública (cole em LicencaConfiguration.java):');
console.log(publica);
