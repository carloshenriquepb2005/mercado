import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { IonContent, IonIcon } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import {
  chevronForwardOutline, documentTextOutline, keyOutline, serverOutline, timeOutline
} from 'ionicons/icons';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { LicenseApiService } from '../../../../core/license/license-api.service';
import { trialEndingSoon, type LicenseStatus } from '../../../../core/license/license-status';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { BottomNavigationComponent } from '../../../../shared/ui/bottom-navigation/bottom-navigation.component';
import { CashierPasswordModalComponent } from '../../components/cashier-password-modal/cashier-password-modal.component';

const ADMINISTRATOR_PROFILE = 3;

@Component({
  selector: 'app-menu-page',
  standalone: true,
  imports: [IonContent, IonIcon, AppHeaderComponent, BottomNavigationComponent, CashierPasswordModalComponent],
  templateUrl: './menu.page.html',
  styleUrl: './menu.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class MenuPage implements OnInit {
  private readonly router = inject(Router);
  private readonly session = inject(AuthSessionService);
  private readonly license = inject(LicenseApiService);

  readonly modalOpen = signal(false);
  readonly logsModalOpen = signal(false);
  readonly isAdministrator = computed(() => this.session.user()?.perfil === ADMINISTRATOR_PROFILE);
  readonly licenseStatus = signal<LicenseStatus | null>(null);
  readonly trialWarning = computed(() => trialEndingSoon(this.licenseStatus()));

  constructor() {
    addIcons({ chevronForwardOutline, documentTextOutline, keyOutline, serverOutline, timeOutline });
  }

  ngOnInit(): void {
    // O aviso de fim do teste é opcional: sem resposta do servidor, o menu segue sem ele.
    this.license.status().subscribe({ next: (status) => this.licenseStatus.set(status), error: () => undefined });
  }

  openLicense(): void {
    void this.router.navigateByUrl('/licenca');
  }

  openServerConfiguration(): void {
    this.modalOpen.set(true);
  }

  openMyHistory(): void {
    void this.router.navigateByUrl('/menu/historico');
  }

  openChangeLogs(): void {
    if (!this.isAdministrator()) return;
    this.logsModalOpen.set(true);
  }

  closeModal(): void {
    this.modalOpen.set(false);
  }

  closeLogsModal(): void {
    this.logsModalOpen.set(false);
  }

  confirmLogsAccess(): void {
    this.logsModalOpen.set(false);
    void this.router.navigateByUrl('/menu/logs');
  }

  confirmAccess(): void {
    this.modalOpen.set(false);
    void this.router.navigateByUrl('/configuracao-servidor');
  }
}
