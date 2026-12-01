import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { throwError } from 'rxjs';
import type { Observable } from 'rxjs';
import { AuthSessionService } from '../../../core/auth/auth-session.service';
import { ApiConfigService } from '../../../core/config/api-config.service';
import { AppError } from '../../../core/http/app-error';
import type { EntradaEstoqueRequest, EntradaEstoqueResponse } from '../models/entrada-estoque';
import type { ProdutoResponse } from '../models/produto-response';

const SESSION_EXPIRED_MESSAGE = 'Sua sessão expirou. Entre novamente para continuar.';

@Injectable({ providedIn: 'root' })
export class ProdutoApiService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ApiConfigService);
  private readonly session = inject(AuthSessionService);

  buscarPorCodigo(ean: string): Observable<ProdutoResponse> {
    return this.http.get<ProdutoResponse>(`${this.config.baseUrl()}/api/produtos/${encodeURIComponent(ean)}`);
  }

  /** O usuário logado vai no corpo (nunca em URL ou cabeçalho) para a API validar e gravar o log. */
  atualizarPreco(produtoId: number, novoPreco: number): Observable<void> {
    const usuario = this.session.userCredentials();
    if (!usuario) return throwError(() => new AppError(401, SESSION_EXPIRED_MESSAGE));
    return this.http.patch<void>(`${this.config.baseUrl()}/api/produtos/${produtoId}`, { novoPreco, usuario });
  }

  registrarEntradaEstoque(produtoId: number, entrada: EntradaEstoqueRequest): Observable<EntradaEstoqueResponse> {
    const usuario = this.session.userCredentials();
    if (!usuario) return throwError(() => new AppError(401, SESSION_EXPIRED_MESSAGE));
    const { quantidade, precoCusto, dataVencimento } = entrada;
    const body = dataVencimento
      ? { quantidade, precoCusto, dataVencimento, usuario }
      : { quantidade, precoCusto, usuario };
    return this.http.post<EntradaEstoqueResponse>(
      `${this.config.baseUrl()}/api/produtos/${produtoId}/entrada-estoque`, body);
  }
}
