import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Observable } from 'rxjs';
import { sessionCredentialsContext } from '../../../core/auth/session-credentials.context';
import { ApiConfigService } from '../../../core/config/api-config.service';
import type {
  AdminCredentials, CadastrarUsuarioRequest, EditarUsuarioRequest, PerfilAcesso, Usuario
} from '../models/user-management';

@Injectable({ providedIn: 'root' })
export class UserApiService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ApiConfigService);

  listarPerfis(): Observable<PerfilAcesso[]> {
    return this.http.get<PerfilAcesso[]>(`${this.config.baseUrl()}/api/usuarios/perfis-acesso`);
  }

  /** POST apenas para levar as credenciais do administrador no corpo (nunca em URL ou cabeçalho). */
  listarUsuarios(administrador: AdminCredentials): Observable<Usuario[]> {
    return this.http.post<Usuario[]>(`${this.config.baseUrl()}/api/usuarios/consulta`, { administrador },
      { context: sessionCredentialsContext() });
  }

  cadastrar(request: CadastrarUsuarioRequest): Observable<Usuario> {
    return this.http.post<Usuario>(`${this.config.baseUrl()}/api/usuarios`, request,
      { context: sessionCredentialsContext() });
  }

  editar(codigo: number, request: EditarUsuarioRequest): Observable<Usuario> {
    const { senha, perfil, administrador } = request;
    const body: EditarUsuarioRequest = senha ? { senha, perfil, administrador } : { perfil, administrador };
    return this.http.patch<Usuario>(`${this.config.baseUrl()}/api/usuarios/${codigo}`, body,
      { context: sessionCredentialsContext() });
  }
}
