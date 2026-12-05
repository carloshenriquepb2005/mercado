import { cloudflareTest, readD1Migrations } from '@cloudflare/vitest-plugin';
import { defineConfig } from 'vitest/config';

// Chave privada EXCLUSIVA DOS TESTES (a mesma do teste de contrato do backend Java). Não é a chave
// de produção, que existe apenas como secret do Worker.
export const CHAVE_PRIVADA_TESTE = 'MC4CAQAwBQYDK2VwBCIEIJ1lA7+pY6zMDb+uTA1YGwoNcdN8bItsqZEuAsKUoQQB';

export default defineConfig(async () => {
  const migrations = await readD1Migrations('./migrations');
  return {
    plugins: [
      cloudflareTest({
        wrangler: { configPath: './wrangler.jsonc' },
        miniflare: {
          bindings: {
            TEST_MIGRATIONS: migrations,
            LICENCA_CHAVE_PRIVADA: CHAVE_PRIVADA_TESTE,
            ACCESS_TEAM_DOMAIN: 'teste.cloudflareaccess.com',
            ACCESS_AUD: 'aud-de-teste'
          }
        }
      })
    ],
    test: { setupFiles: ['./test/aplicar-migrations.ts'] }
  };
});
