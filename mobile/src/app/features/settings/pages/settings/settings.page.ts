import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { IonContent, IonIcon } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { chevronForwardOutline, serverOutline } from 'ionicons/icons';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { BottomNavigationComponent } from '../../../../shared/ui/bottom-navigation/bottom-navigation.component';
import { CashierPasswordModalComponent } from '../../components/cashier-password-modal/cashier-password-modal.component';

@Component({
  selector: 'app-settings-page',
  standalone: true,
  imports: [IonContent, IonIcon, AppHeaderComponent, BottomNavigationComponent, CashierPasswordModalComponent],
  templateUrl: './settings.page.html',
  styleUrl: './settings.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class SettingsPage {
  private readonly router = inject(Router);

  readonly modalOpen = signal(false);

  constructor() {
    addIcons({ chevronForwardOutline, serverOutline });
  }

  openServerConfiguration(): void {
    this.modalOpen.set(true);
  }

  closeModal(): void {
    this.modalOpen.set(false);
  }

  confirmAccess(): void {
    this.modalOpen.set(false);
    void this.router.navigateByUrl('/configuracao-servidor');
  }
}
