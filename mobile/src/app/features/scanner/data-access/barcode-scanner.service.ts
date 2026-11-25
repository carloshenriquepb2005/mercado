import { inject, Injectable } from '@angular/core';
import { BarcodeFormat, GoogleBarcodeScannerModuleInstallState } from '@capacitor-mlkit/barcode-scanning';
import { BARCODE_SCANNER } from './barcode-scanner.port';

export class ScannerPermissionDeniedError extends Error {
  constructor() {
    super('Permissão de câmera não concedida.');
    this.name = 'ScannerPermissionDeniedError';
  }
}

export class ScannerModuleUnavailableError extends Error {
  constructor() {
    super('Módulo do leitor de código de barras indisponível.');
    this.name = 'ScannerModuleUnavailableError';
  }
}

const MODULE_INSTALL_TIMEOUT_MS = 180_000;
const SCAN_CANCELED_MESSAGE = 'scan canceled';

@Injectable({ providedIn: 'root' })
export class BarcodeScannerService {
  private readonly scanner = inject(BARCODE_SCANNER);

  async scan(): Promise<string | null> {
    const currentPermission = await this.scanner.checkPermissions();
    const cameraPermission = currentPermission.camera === 'granted'
      ? currentPermission.camera
      : (await this.scanner.requestPermissions()).camera;

    if (cameraPermission !== 'granted') {
      throw new ScannerPermissionDeniedError();
    }

    await this.ensureScannerModule();

    try {
      const result = await this.scanner.scan({
        formats: [BarcodeFormat.Ean8, BarcodeFormat.Ean13, BarcodeFormat.UpcA,
          BarcodeFormat.UpcE, BarcodeFormat.Code128]
      });
      const barcode = result.barcodes[0];
      return (barcode?.rawValue ?? barcode?.displayValue ?? '').trim() || null;
    } catch (error: unknown) {
      if (error instanceof Error && error.message.toLowerCase().includes(SCAN_CANCELED_MESSAGE)) {
        return null;
      }
      throw error;
    } finally {
      await this.scanner.stopScan().catch(() => undefined);
    }
  }

  async stop(): Promise<void> {
    await this.scanner.stopScan();
  }

  /**
   * O leitor usa o módulo do Google Play Services, que só vem pré-instalado quando o app
   * é instalado pela Play Store. Em APK instalado manualmente ele é baixado no primeiro uso.
   */
  private async ensureScannerModule(): Promise<void> {
    const { available } = await this.scanner.isGoogleBarcodeScannerModuleAvailable()
      .catch(() => ({ available: false }));
    if (available) return;

    let finish: (error?: Error) => void = () => undefined;
    const installed = new Promise<void>((resolve, reject) => {
      finish = (error) => (error ? reject(error) : resolve());
    });
    const timer = setTimeout(() => finish(new ScannerModuleUnavailableError()), MODULE_INSTALL_TIMEOUT_MS);
    const handle = await this.scanner.addListener('googleBarcodeScannerModuleInstallProgress', ({ state }) => {
      if (state === GoogleBarcodeScannerModuleInstallState.COMPLETED) finish();
      if (state === GoogleBarcodeScannerModuleInstallState.FAILED
        || state === GoogleBarcodeScannerModuleInstallState.CANCELED) {
        finish(new ScannerModuleUnavailableError());
      }
    });

    try {
      await this.scanner.installGoogleBarcodeScannerModule()
        .catch(() => { throw new ScannerModuleUnavailableError(); });
      await installed;
    } finally {
      clearTimeout(timer);
      await handle.remove().catch(() => undefined);
    }
  }
}
