import { HttpErrorResponse, type HttpInterceptorFn } from '@angular/common/http';
import { inject, Injector } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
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
 * Códigos cuja mensagem vem pronta do servidor para o usuário: os de licença e os dados inválidos
 * (400), que dizem exatamente qual campo corrigir, como "Informe um CNPJ válido.".
 */
const SERVER_MESSAGE_CODES = new Set([
  'LICENCA_INVALIDA', 'LICENCA_RECUSADA', 'SERVIDOR_LICENCA_INDISPONIVEL', 'DADOS_INVALIDOS'
]);
const LICENSE_ROUTE = '/licenca';

function serverError(error: unknown): { code: string; message: string } | null {
  if (!(error instanceof HttpErrorResponse)) return null;
  const body = error.error as { code?: unknown; message?: unknown } | null;
  return body !== null && typeof body === 'object' && typeof body.code === 'string'
    && SERVER_MESSAGE_CODES.has(body.code) && typeof body.message === 'string' && body.message.trim() !== ''
    ? { code: body.code, message: body.message }
    : null;
}

export const appErrorInterceptor: HttpInterceptorFn = (request, next) => {
  const injector = inject(Injector);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof AppError) return throwError(() => error);
      const status = error instanceof HttpErrorResponse ? error.status : 500;
      const server = serverError(error);
      if (server?.code === 'LICENCA_INVALIDA') {
        // A licença do servidor está bloqueada: leva o usuário para a tela de licença.
        const router = injector.get(Router);
        if (!router.url.startsWith(LICENSE_ROUTE)) void router.navigateByUrl(LICENSE_ROUTE, { replaceUrl: true });
      }
      return throwError(() => new AppError(status, server?.message ?? messages[status] ?? messages[500]));
    })
  );
};
