import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Observable } from 'rxjs';
import { ApiConfigService } from '../../../core/config/api-config.service';
import type { CadastrarUsuarioRequest, PerfilAcesso, UsuarioCadastrado } from '../models/user-registration';

@Injectable({ providedIn: 'root' })
export class UserApiService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ApiConfigService);

  listarPerfis(): Observable<PerfilAcesso[]> {
    return this.http.get<PerfilAcesso[]>(`${this.config.baseUrl()}/api/usuarios/perfis-acesso`);
  }

  cadastrar(request: CadastrarUsuarioRequest): Observable<UsuarioCadastrado> {
    return this.http.post<UsuarioCadastrado>(`${this.config.baseUrl()}/api/usuarios`, request);
  }
}
