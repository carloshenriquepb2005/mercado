import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ApiConfigService } from '../config/api-config.service';
import { LicenseApiService } from './license-api.service';
import { trialEndingSoon, type LicenseStatus } from './license-status';

describe('LicenseApiService', () => {
  const config = jasmine.createSpyObj<ApiConfigService>('config', ['baseUrl']);
  let service: LicenseApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    config.baseUrl.and.returnValue('http://servidor:8080');
    TestBed.configureTestingModule({ providers: [
      provideHttpClient(), provideHttpClientTesting(), { provide: ApiConfigService, useValue: config }
    ] });
    service = TestBed.inject(LicenseApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta a situação da licença', () => {
    service.status().subscribe();
    expect(http.expectOne('http://servidor:8080/api/licenca/status').request.method).toBe('GET');
  });

  it('ativa o teste com as credenciais do administrador', () => {
    const activation = { cnpj: '11.222.333/0001-81', email: 'a@b.com',
      administrador: { username: 'Admin', password: 'segredo' } };
    service.activateTrial(activation).subscribe();
    const request = http.expectOne('http://servidor:8080/api/licenca/ativar-teste');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(activation);
  });

  it('confirma a licença na hora', () => {
    service.sync().subscribe();
    const request = http.expectOne('http://servidor:8080/api/licenca/sincronizar');
    expect(request.request.method).toBe('POST');
  });
});

describe('trialEndingSoon', () => {
  const status = (parcial: Partial<LicenseStatus>): LicenseStatus => ({
    situacao: 'ATIVA', ativa: true, tipo: 'TESTE', cnpj: null, expiraEm: null, diasRestantes: 7,
    validoAte: null, mensagem: '', ...parcial
  });

  it('avisa somente no teste ativo com 7 dias ou menos', () => {
    expect(trialEndingSoon(status({}))).toBeTrue();
    expect(trialEndingSoon(status({ diasRestantes: 8 }))).toBeFalse();
    expect(trialEndingSoon(status({ diasRestantes: null }))).toBeFalse();
    expect(trialEndingSoon(status({ tipo: 'PAGA' }))).toBeFalse();
    expect(trialEndingSoon(status({ ativa: false, situacao: 'EXPIRADA' }))).toBeFalse();
    expect(trialEndingSoon(null)).toBeFalse();
  });
});
