import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { IonContent, IonIcon } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { chevronForwardOutline, documentTextOutline, serverOutline, timeOutline } from 'ionicons/icons';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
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
export class MenuPage {
  private readonly router = inject(Router);
  private readonly session = inject(AuthSessionService);

  readonly modalOpen = signal(false);
  readonly logsModalOpen = signal(false);
  readonly isAdministrator = computed(() => this.session.user()?.perfil === ADMINISTRATOR_PROFILE);

  constructor() {
    addIcons({ chevronForwardOutline, documentTextOutline, serverOutline, timeOutline });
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
