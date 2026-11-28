import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ApiConfigService } from '../../../core/config/api-config.service';
import { UserApiService } from './user-api.service';

describe('UserApiService', () => {
  let service: UserApiService;
  let http: HttpTestingController;
  const config = jasmine.createSpyObj<ApiConfigService>('config', ['baseUrl']);
  const administrador = { username: 'Admin', password: 'segredo' };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ApiConfigService, useValue: config }]
    });
    config.baseUrl.and.returnValue('http://servidor:8080');
    service = TestBed.inject(UserApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lista os perfis de acesso', () => {
    service.listarPerfis().subscribe((perfis) => expect(perfis.length).toBe(2));
    const request = http.expectOne('http://servidor:8080/api/usuarios/perfis-acesso');
    expect(request.request.method).toBe('GET');
    request.flush([{ id: 1, descricao: 'Usuário' }, { id: 3, descricao: 'Administrador' }]);
  });

  it('lista os usuários com as credenciais do administrador no corpo, nunca na URL', () => {
    service.listarUsuarios(administrador).subscribe((usuarios) => expect(usuarios[0].nome).toBe('ANA'));
    const request = http.expectOne('http://servidor:8080/api/usuarios/consulta');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ administrador });
    expect(request.request.urlWithParams).not.toContain('segredo');
    expect(request.request.headers.keys().length).toBe(0);
    request.flush([{ codigo: 7, nome: 'ANA', perfil: 2 }]);
  });

  it('envia o cadastro com as credenciais do administrador', () => {
    const body = { nome: 'Maria', senha: '1234', perfil: 2, administrador };
    service.cadastrar(body).subscribe((usuario) => expect(usuario.codigo).toBe(60));
    const request = http.expectOne('http://servidor:8080/api/usuarios');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    request.flush({ codigo: 60, nome: 'MARIA', perfil: 2 });
  });

  it('edita senha e perfil pelo código com PATCH', () => {
    service.editar(7, { senha: 'nova', perfil: 2, administrador })
      .subscribe((usuario) => expect(usuario.perfil).toBe(2));
    const request = http.expectOne('http://servidor:8080/api/usuarios/7');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ senha: 'nova', perfil: 2, administrador });
    request.flush({ codigo: 7, nome: 'ANA', perfil: 2 });
  });

  it('não envia a senha quando ela estiver vazia, para manter a atual', () => {
    service.editar(7, { senha: '', perfil: 3, administrador }).subscribe();
    const request = http.expectOne('http://servidor:8080/api/usuarios/7');
    expect(request.request.body).toEqual({ perfil: 3, administrador });
    expect('senha' in (request.request.body as object)).toBeFalse();
    request.flush({ codigo: 7, nome: 'ANA', perfil: 3 });
  });
});
