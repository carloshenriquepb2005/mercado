import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Observable } from 'rxjs';
import { sessionCredentialsContext } from '../../../core/auth/session-credentials.context';
import { ApiConfigService } from '../../../core/config/api-config.service';
import type { AdminCredentials } from '../../user-management/models/user-management';
import type { FiltroLogs, PaginaLogs } from '../models/change-log';

/** Corpo dos filtros: só os campos preenchidos, e a hora só junto com a data correspondente. */
function filterBody(filtro: FiltroLogs): Record<string, unknown> {
  const { pagina, tamanho, busca, acao, dataInicial, horaInicial, dataFinal, horaFinal } = filtro;
  return {
    pagina,
    tamanho,
    ...(busca?.trim() ? { busca: busca.trim() } : {}),
    ...(acao ? { acao } : {}),
    ...(dataInicial ? { dataInicial } : {}),
    ...(dataInicial && horaInicial ? { horaInicial } : {}),
    ...(dataFinal ? { dataFinal } : {}),
    ...(dataFinal && horaFinal ? { horaFinal } : {})
  };
}

@Injectable({ providedIn: 'root' })
export class ChangeLogApiService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ApiConfigService);

  /**
   * POST apenas para levar as credenciais do administrador no corpo (nunca em URL ou cabeçalho).
   * Filtros vazios não são enviados.
   */
  consultar(administrador: AdminCredentials, filtro: FiltroLogs): Observable<PaginaLogs> {
    return this.http.post<PaginaLogs>(`${this.config.baseUrl()}/api/logs-alteracoes/consulta`,
      { administrador, ...filterBody(filtro) }, { context: sessionCredentialsContext() });
  }

  /**
   * Histórico do próprio usuário (qualquer perfil), com os mesmos filtros da consulta do administrador. A API
   * filtra pelo usuário autenticado: não há campo de filtro por nome. As credenciais vão no corpo, nunca em URL
   * ou cabeçalho.
   */
  meuHistorico(usuario: AdminCredentials, filtro: FiltroLogs): Observable<PaginaLogs> {
    return this.http.post<PaginaLogs>(`${this.config.baseUrl()}/api/logs-alteracoes/meu-historico`,
      { usuario, ...filterBody(filtro) }, { context: sessionCredentialsContext() });
  }
}
