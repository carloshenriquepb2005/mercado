import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import {
  IonButton,
  IonContent,
  IonIcon,
  IonSpinner,
} from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { barcodeOutline, closeOutline } from 'ionicons/icons';
import { ConnectivityService } from '../../../../core/connectivity/connectivity.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { BottomNavigationComponent } from '../../../../shared/ui/bottom-navigation/bottom-navigation.component';
import { ConnectionStatusComponent } from '../../../../shared/ui/connection-status/connection-status.component';
import { PageStateComponent } from '../../../../shared/ui/page-state/page-state.component';
import { isValidProductCode } from '../../../../shared/utils/product-code.util';
import { ScannerFrameComponent } from '../../components/scanner-frame/scanner-frame.component';
import {
  BarcodeScannerService,
  ScannerModuleUnavailableError,
  ScannerPermissionDeniedError
} from '../../data-access/barcode-scanner.service';

export type ScannerMode = 'consulta' | 'alteracao' | 'entrada';

const SCANNER_DESTINATIONS: Readonly<Record<ScannerMode, string>> = {
  consulta: '/consulta-estoque',
  alteracao: '/produto',
  entrada: '/entrada-estoque'
};

const SCANNER_TITLES: Readonly<Record<ScannerMode, string>> = {
  consulta: 'CONSULTA DE ESTOQUE',
  alteracao: 'ALTERAÇÃO DE PREÇO',
  entrada: 'ENTRADA NO ESTOQUE'
};

const scannerModeFrom = (value: string | null): ScannerMode =>
  value === 'alteracao' || value === 'entrada' ? value : 'consulta';

@Component({
  selector: 'app-scanner-page',
  standalone: true,
  imports: [ReactiveFormsModule, IonButton, IonContent, IonIcon, IonSpinner,
    AppHeaderComponent, BottomNavigationComponent,
    ConnectionStatusComponent, PageStateComponent, ScannerFrameComponent],
  templateUrl: './scanner.page.html',
  styleUrl: './scanner.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ScannerPage implements OnInit {
  readonly connectivity = inject(ConnectivityService);
  private readonly scanner = inject(BarcodeScannerService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);

  private leaving = false;
  readonly scanning = signal(false);
  readonly title = () => SCANNER_TITLES[this.mode];
  readonly manualModalOpen = signal(false);
  readonly mode = scannerModeFrom(this.route.snapshot.paramMap.get('modo'));
  readonly manualCode = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(13), Validators.pattern(/^\d+$/)]
  });

  constructor() {
    addIcons({ barcodeOutline, closeOutline });
  }

  ngOnInit(): void {
    this.retryConnection();
  }

  retryConnection(): void {
    this.connectivity.check().subscribe();
  }

  ionViewWillEnter(): void {
    this.leaving = false;
  }

  /** Saiu da tela (voltar do aparelho, menu): o resultado do leitor deixa de interessar. */
  ionViewWillLeave(): void {
    this.leaving = true;
    if (this.scanning()) void this.scanner.stop().catch(() => undefined);
  }

  async startScan(): Promise<void> {
    if (this.scanning() || this.connectivity.state() !== 'online') return;
    this.scanning.set(true);
    try {
      const code = await this.scanner.scan();
      // Cancelar (código nulo) ou ter saído da tela não é erro nem gera navegação.
      if (code && !this.leaving) {
        if (!isValidProductCode(code)) {
          await this.presentMessage('O código lido não é um EAN numérico válido.');
          return;
        }
        await this.navigateToProduct(code);
      }
    } catch (error: unknown) {
      if (!this.leaving) await this.presentMessage(this.scanErrorMessage(error));
    } finally {
      this.scanning.set(false);
    }
  }

  enterManually(): void {
    this.manualCode.reset();
    this.manualModalOpen.set(true);
  }

  closeManualModal(): void {
    this.manualModalOpen.set(false);
  }

  searchManualCode(): void {
    const code = this.manualCode.value.trim();
    if (this.manualCode.invalid || !isValidProductCode(code)) {
      this.manualCode.markAsTouched();
      return;
    }
    this.manualModalOpen.set(false);
    void this.navigateToProduct(code);
  }

  private scanErrorMessage(error: unknown): string {
    if (error instanceof ScannerPermissionDeniedError) {
      return 'Permita o uso da câmera nas configurações do aparelho.';
    }
    if (error instanceof ScannerModuleUnavailableError) {
      return 'Não foi possível baixar o leitor do Google. Verifique a internet e a Play Store do aparelho, ou digite o código.';
    }
    return 'Não foi possível iniciar o leitor. Tente novamente.';
  }

  private async presentMessage(message: string): Promise<void> {
    await this.notifications.show(message, { color: 'danger' });
  }

  private navigateToProduct(code: string): Promise<boolean> {
    return this.router.navigate([SCANNER_DESTINATIONS[this.mode], code]);
  }
}
