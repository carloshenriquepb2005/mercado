import { AppError } from '../../../core/http/app-error';

export const PRODUTO_NAO_ENCONTRADO_CODE = 'PRODUTO_NAO_ENCONTRADO';
export const PRODUTO_NAO_ENCONTRADO_TITLE = 'Produto não encontrado';

/** Título da tela de erro: "Produto não encontrado" para o 404 de produto, o título padrão da tela nos demais. */
export function productErrorTitle(error: unknown, defaultTitle: string): string {
  return error instanceof AppError && error.code === PRODUTO_NAO_ENCONTRADO_CODE
    ? PRODUTO_NAO_ENCONTRADO_TITLE
    : defaultTitle;
}
