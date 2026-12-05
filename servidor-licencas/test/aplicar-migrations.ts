import { applyD1Migrations } from 'cloudflare:test';
import { env } from 'cloudflare:workers';

declare global {
  namespace Cloudflare {
    interface Env {
      DB: D1Database;
      TEST_MIGRATIONS: import('cloudflare:test').D1Migration[];
      LICENCA_CHAVE_PRIVADA: string;
      ACCESS_TEAM_DOMAIN: string;
      ACCESS_AUD: string;
    }
  }
}

await applyD1Migrations(env.DB, env.TEST_MIGRATIONS);
