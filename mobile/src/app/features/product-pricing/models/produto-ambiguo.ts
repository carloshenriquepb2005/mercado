import { AppError } from '../../../core/http/app-error';
import type { ProdutoResponse } from './produto-response';

/**
 * Candidatos de um erro PRODUTO_AMBIGUO (o código lido está ligado a mais de um produto no cadastro), ou
 * nulo para qualquer outro erro.
 */
export function ambiguousCandidates(error: unknown): ProdutoResponse[] | null {
  if (!(error instanceof AppError) || error.code !== 'PRODUTO_AMBIGUO') return null;
  const details = error.details as { produtos?: unknown } | null;
  const produtos = details?.produtos;
  return Array.isArray(produtos) && produtos.length > 0 ? produtos as ProdutoResponse[] : null;
}
