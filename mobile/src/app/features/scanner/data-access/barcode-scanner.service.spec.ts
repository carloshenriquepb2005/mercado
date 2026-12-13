import { TestBed } from '@angular/core/testing';
import { GoogleBarcodeScannerModuleInstallState } from '@capacitor-mlkit/barcode-scanning';
import { BARCODE_SCANNER, type BarcodeScannerPort } from './barcode-scanner.port';
import {
  BarcodeScannerService,
  ScannerModuleUnavailableError,
  ScannerPermissionDeniedError
} from './barcode-scanner.service';

describe('BarcodeScannerService', () => {
  let scanner: jasmine.SpyObj<BarcodeScannerPort>;
  let service: BarcodeScannerService;

  beforeEach(() => {
    scanner = jasmine.createSpyObj<BarcodeScannerPort>('scanner',
      ['checkPermissions', 'requestPermissions', 'scan', 'stopScan',
        'isGoogleBarcodeScannerModuleAvailable', 'installGoogleBarcodeScannerModule', 'addListener']);
    scanner.stopScan.and.resolveTo();
    scanner.isGoogleBarcodeScannerModuleAvailable.and.resolveTo({ available: true });
    TestBed.configureTestingModule({ providers: [{ provide: BARCODE_SCANNER, useValue: scanner }] });
    service = TestBed.inject(BarcodeScannerService);
  });

  it('lê conteúdo com permissão já concedida e finaliza', async () => {
    scanner.checkPermissions.and.resolveTo({ camera: 'granted' });
    scanner.scan.and.resolveTo({ barcodes: [{ rawValue: '00123' }] });
    await expectAsync(service.scan()).toBeResolvedTo('00123');
    expect(scanner.requestPermissions).not.toHaveBeenCalled();
    expect(scanner.stopScan).toHaveBeenCalled();
  });

  it('solicita permissão quando necessário', async () => {
    scanner.checkPermissions.and.resolveTo({ camera: 'prompt' });
    scanner.requestPermissions.and.resolveTo({ camera: 'granted' });
    scanner.scan.and.resolveTo({ barcodes: [{ displayValue: '789' }] });
    await expectAsync(service.scan()).toBeResolvedTo('789');
  });

  it('rejeita permissão negada sem abrir scanner', async () => {
    scanner.checkPermissions.and.resolveTo({ camera: 'denied' });
    scanner.requestPermissions.and.resolveTo({ camera: 'denied' });
    await expectAsync(service.scan()).toBeRejectedWithError(ScannerPermissionDeniedError);
    expect(scanner.scan).not.toHaveBeenCalled();
  });

  it('retorna nulo no cancelamento e finaliza também quando há erro', async () => {
    scanner.checkPermissions.and.resolveTo({ camera: 'granted' });
    scanner.scan.and.resolveTo({ barcodes: [] });
    await expectAsync(service.scan()).toBeResolvedTo(null);

    scanner.scan.and.rejectWith(new Error('camera'));
    await expectAsync(service.scan()).toBeRejected();
    expect(scanner.stopScan).toHaveBeenCalledTimes(2);
  });

  describe('módulo do leitor Google', () => {
    const remove = jasmine.createSpy('remove').and.resolveTo();
    let emit: (state: number) => void;

    beforeEach(() => {
      remove.calls.reset();
      scanner.checkPermissions.and.resolveTo({ camera: 'granted' });
      scanner.isGoogleBarcodeScannerModuleAvailable.and.resolveTo({ available: false });
      scanner.addListener.and.callFake(async (_event, listener) => {
        emit = (state) => listener({ state });
        return { remove };
      });
      scanner.installGoogleBarcodeScannerModule.and.resolveTo();
    });

    it('instala o módulo ausente, aguarda a conclusão e lê o código', async () => {
      scanner.scan.and.resolveTo({ barcodes: [{ rawValue: '789' }] });
      const result = service.scan();
      await new Promise((resolve) => setTimeout(resolve));
      expect(scanner.scan).not.toHaveBeenCalled();
      emit(GoogleBarcodeScannerModuleInstallState.COMPLETED);
      await expectAsync(result).toBeResolvedTo('789');
      expect(scanner.installGoogleBarcodeScannerModule).toHaveBeenCalled();
      expect(remove).toHaveBeenCalled();
    });

    it('não instala quando o módulo já está disponível', async () => {
      scanner.isGoogleBarcodeScannerModuleAvailable.and.resolveTo({ available: true });
      scanner.scan.and.resolveTo({ barcodes: [{ rawValue: '1' }] });
      await service.scan();
      expect(scanner.installGoogleBarcodeScannerModule).not.toHaveBeenCalled();
    });

    it('rejeita quando a instalação falha ou é cancelada', async () => {
      const result = service.scan();
      await new Promise((resolve) => setTimeout(resolve));
      emit(GoogleBarcodeScannerModuleInstallState.FAILED);
      await expectAsync(result).toBeRejectedWithError(ScannerModuleUnavailableError);
      expect(scanner.scan).not.toHaveBeenCalled();
      expect(remove).toHaveBeenCalled();
    });

    it('rejeita quando o pedido de instalação é recusado', async () => {
      scanner.installGoogleBarcodeScannerModule.and.rejectWith(new Error('sem play services'));
      await expectAsync(service.scan()).toBeRejectedWithError(ScannerModuleUnavailableError);
    });
  });

  it('retorna nulo quando o usuário cancela a leitura', async () => {
    scanner.checkPermissions.and.resolveTo({ camera: 'granted' });
    scanner.scan.and.rejectWith(new Error('scan canceled.'));
    await expectAsync(service.scan()).toBeResolvedTo(null);
    expect(scanner.stopScan).toHaveBeenCalled();
  });

  it('trata como cancelamento qualquer grafia vinda do leitor', async () => {
    scanner.checkPermissions.and.resolveTo({ camera: 'granted' });
    for (const message of ['Code scanner cancelled', 'scan canceled.', 'Scan CANCELLED by user']) {
      scanner.scan.and.rejectWith(new Error(message));
      await expectAsync(service.scan()).toBeResolvedTo(null);
    }
    scanner.scan.and.rejectWith({ message: 'Barcode scanner was cancelled' });
    await expectAsync(service.scan()).toBeResolvedTo(null);
  });

  it('mantém o erro quando a falha do leitor não é cancelamento', async () => {
    scanner.checkPermissions.and.resolveTo({ camera: 'granted' });
    scanner.scan.and.rejectWith(new Error('camera ocupada'));
    await expectAsync(service.scan()).toBeRejectedWithError('camera ocupada');
  });

  it('permite interromper explicitamente', async () => {
    await service.stop();
    expect(scanner.stopScan).toHaveBeenCalled();
  });
});
