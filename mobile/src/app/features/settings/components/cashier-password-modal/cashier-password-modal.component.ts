import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { IonIcon, IonSpinner } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { closeOutline, eyeOffOutline, eyeOutline, personAddOutline, serverOutline } from 'ionicons/icons';
import { finalize } from 'rxjs';
import { SettingsAccessService } from '../../../../core/config/settings-access.service';
import { ConfigurationApiService } from '../../data-access/configuration-api.service';

@Component({
  selector: 'app-cashier-password-modal',
  standalone: true,
  imports: [ReactiveFormsModule, IonIcon, IonSpinner],
  templateUrl: './cashier-password-modal.component.html',
  styleUrl: './cashier-password-modal.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class CashierPasswordModalComponent {
  private readonly api = inject(ConfigurationApiService);
  private readonly access = inject(SettingsAccessService);

  readonly description = input.required<string>();
  readonly icon = input<'server-outline' | 'person-add-outline'>('server-outline');
  readonly confirmed = output<void>();
  readonly closed = output<void>();

  readonly showPassword = signal(false);
  readonly submitting = signal(false);
  readonly errorMessage = signal('');
  readonly password = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(10)]
  });

  constructor() {
    addIcons({ closeOutline, eyeOffOutline, eyeOutline, personAddOutline, serverOutline });
  }

  close(): void {
    if (!this.submitting()) this.closed.emit();
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  validatePassword(): void {
    if (this.password.invalid || this.submitting()) {
      this.password.markAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set('');
    this.api.validateCashierPassword(this.password.value).pipe(
      finalize(() => this.submitting.set(false))
    ).subscribe({
      next: () => {
        this.access.unlock();
        this.confirmed.emit();
      },
      error: () => this.errorMessage.set('Senha do caixa incorreta.')
    });
  }
}
