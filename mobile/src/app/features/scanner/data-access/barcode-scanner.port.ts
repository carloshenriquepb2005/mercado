import { InjectionToken } from '@angular/core';
import type { BarcodeFormat } from '@capacitor-mlkit/barcode-scanning';

export type CameraPermission = 'prompt' | 'prompt-with-rationale' | 'granted' | 'denied' | 'limited';

export interface ScannerModuleInstallEvent {
  state: number;
}

export interface ScannerListenerHandle {
  remove(): Promise<void>;
}

export interface BarcodeScannerPort {
  checkPermissions(): Promise<{ camera: CameraPermission }>;
  requestPermissions(): Promise<{ camera: CameraPermission }>;
  scan(options: { formats: BarcodeFormat[] }): Promise<{
    barcodes: Array<{ rawValue?: string; displayValue?: string }>;
  }>;
  stopScan(): Promise<void>;
  isGoogleBarcodeScannerModuleAvailable(): Promise<{ available: boolean }>;
  installGoogleBarcodeScannerModule(): Promise<void>;
  addListener(
    eventName: 'googleBarcodeScannerModuleInstallProgress',
    listener: (event: ScannerModuleInstallEvent) => void
  ): Promise<ScannerListenerHandle>;
}

export const BARCODE_SCANNER = new InjectionToken<BarcodeScannerPort>('BARCODE_SCANNER');

