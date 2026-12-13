import { HttpErrorResponse, type HttpInterceptorFn } from '@angular/common/http';
import { inject, Injector } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { USES_SESSION_CREDENTIALS } from '../auth/session-credentials.context';
import { SESSION_EXPIRED_MESSAGE, SessionExpiryService } from '../auth/session-expiry.service';
import { AppError } from './app-error';

const messages: Readonly<Record<number, string>> = {
  0: 'Não foi possível conectar ao servidor.',
  400: 'Confira os dados informados e tente novamente.',
  401: 'Usuário ou senha inválidos.',
  403: 'Você não tem permissão para realizar esta operação.',
  404: 'Produto não encontrado.',
  409: 'O registro informado já existe.',
  500: 'Ocorreu um erro inesperado.',
  503: 'Servidor ou banco de dados indisponível.'
};

/**
 * Códigos cuja mensagem vem pronta do servidor para o usuário: os de licença, os dados inválidos
 * (400), que dizem exatamente qual campo corrigir, como "Informe um CNPJ válido.", e os conflitos de
 * produto e preço.
 */
const SERVER_MESSAGE_CODES = new Set([
  'LICENCA_INVALIDA', 'LICENCA_RECUSADA', 'SERVIDOR_LICENCA_INDISPONIVEL', 'DADOS_INVALIDOS',
  'PRODUTO_AMBIGUO', 'PRECO_ALTERADO', 'REGISTRO_EM_USO'
]);
/** O título da tela já diz "Produto não encontrado"; a mensagem orienta o que fazer. */
const PRODUCT_NOT_FOUND_MESSAGE = 'Verifique os dados e tente novamente.';
const LICENSE_ROUTE = '/licenca';

interface ServerErrorBody { code: string | null; message: string | null; body: unknown }

function serverError(error: unknown): ServerErrorBody {
  if (!(error instanceof HttpErrorResponse)) return { code: null, message: null, body: null };
  const body = error.error as { code?: unknown; message?: unknown } | null;
  if (body === null || typeof body !== 'object') return { code: null, message: null, body: null };
  const code = typeof body.code === 'string' ? body.code : null;
  const message = code !== null && SERVER_MESSAGE_CODES.has(code)
    && typeof body.message === 'string' && body.message.trim() !== ''
    ? body.message
    : null;
  return { code, message, body };
}

export const appErrorInterceptor: HttpInterceptorFn = (request, next) => {
  const injector = inject(Injector);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof AppError) return throwError(() => error);
      const status = error instanceof HttpErrorResponse ? error.status : 500;
      const server = serverError(error);
      if (server.code === 'LICENCA_INVALIDA') {
        // A licença do servidor está bloqueada: leva o usuário para a tela de licença.
        const router = injector.get(Router);
        if (!router.url.startsWith(LICENSE_ROUTE)) void router.navigateByUrl(LICENSE_ROUTE, { replaceUrl: true });
      }
      if (status === 401 && request.context.get(USES_SESSION_CREDENTIALS)) {
        // A senha guardada na sessão deixou de valer: encerra a sessão e volta ao login.
        injector.get(SessionExpiryService).expire();
        return throwError(() => new AppError(status, SESSION_EXPIRED_MESSAGE, server.code, server.body));
      }
      const fallback = server.code === 'PRODUTO_NAO_ENCONTRADO' ? PRODUCT_NOT_FOUND_MESSAGE : messages[status];
      return throwError(() => new AppError(status, server.message ?? fallback ?? messages[500],
        server.code, server.body));
    })
  );
};
