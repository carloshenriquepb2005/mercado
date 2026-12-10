import { HttpContext, HttpContextToken } from '@angular/common/http';

/**
 * Marca as requisições que levam no corpo as credenciais da sessão. Um 401 nelas significa que a senha
 * guardada na sessão não vale mais (por exemplo, foi trocada por um administrador): a sessão é encerrada
 * e o app volta ao login.
 */
export const USES_SESSION_CREDENTIALS = new HttpContextToken<boolean>(() => false);

export const sessionCredentialsContext = (): HttpContext =>
  new HttpContext().set(USES_SESSION_CREDENTIALS, true);
