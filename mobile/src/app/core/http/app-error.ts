export class AppError extends Error {
  constructor(
    public readonly status: number,
    public readonly userMessage: string,
    /** Código de erro da API (ex.: PRODUTO_AMBIGUO), quando houver. */
    public readonly code: string | null = null,
    /** Corpo do erro devolvido pela API, para os casos que trazem dados além da mensagem. */
    public readonly details: unknown = null
  ) {
    super(userMessage);
    this.name = 'AppError';
  }
}
