import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { throwError } from 'rxjs';
import type { Observable } from 'rxjs';
import { AuthSessionService } from '../../../core/auth/auth-session.service';
import { sessionCredentialsContext } from '../../../core/auth/session-credentials.context';
import { SESSION_EXPIRED_MESSAGE, SessionExpiryService } from '../../../core/auth/session-expiry.service';
import { ApiConfigService } from '../../../core/config/api-config.service';
import { AppError } from '../../../core/http/app-error';
import type { EntradaEstoqueRequest, EntradaEstoqueResponse } from '../models/entrada-estoque';
import type { ProdutoResponse } from '../models/produto-response';

@Injectable({ providedIn: 'root' })
export class ProdutoApiService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ApiConfigService);
  private readonly session = inject(AuthSessionService);
  private readonly sessionExpiry = inject(SessionExpiryService);

  /**
   * `produtoId` escolhe um dos produtos quando o código está ligado a mais de um (erro PRODUTO_AMBIGUO,
   * com os candidatos em `details`).
   */
  buscarPorCodigo(ean: string, produtoId?: number): Observable<ProdutoResponse> {
    const params = produtoId === undefined ? undefined : new HttpParams().set('produtoId', produtoId);
    return this.http.get<ProdutoResponse>(`${this.config.baseUrl()}/api/produtos/${encodeURIComponent(ean)}`,
      { params });
  }

  /**
   * O usuário logado vai no corpo (nunca em URL ou cabeçalho) para a API validar e gravar o log.
   * `precoAnterior` é o preço exibido: se outra pessoa o mudou nesse meio tempo, a API responde 409
   * (PRECO_ALTERADO) e nada é gravado.
   */
  atualizarPreco(produtoId: number, novoPreco: number, precoAnterior: number | null): Observable<void> {
    const usuario = this.session.userCredentials();
    if (!usuario) return this.sessionExpired();
    return this.http.patch<void>(`${this.config.baseUrl()}/api/produtos/${produtoId}`,
      { novoPreco, precoAnterior, usuario }, { context: sessionCredentialsContext() });
  }

  registrarEntradaEstoque(produtoId: number, entrada: EntradaEstoqueRequest): Observable<EntradaEstoqueResponse> {
    const usuario = this.session.userCredentials();
    if (!usuario) return this.sessionExpired();
    const { quantidade, precoCusto, dataVencimento } = entrada;
    const body = dataVencimento
      ? { quantidade, precoCusto, dataVencimento, usuario }
      : { quantidade, precoCusto, usuario };
    return this.http.post<EntradaEstoqueResponse>(
      `${this.config.baseUrl()}/api/produtos/${produtoId}/entrada-estoque`, body,
      { context: sessionCredentialsContext() });
  }

  /** A senha em memória se perdeu (ex.: o app foi reaberto): nada é enviado e o app volta ao login. */
  private sessionExpired(): Observable<never> {
    this.sessionExpiry.expire();
    return throwError(() => new AppError(401, SESSION_EXPIRED_MESSAGE));
  }
}
