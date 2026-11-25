import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { IonButton, IonContent, IonIcon, IonSpinner } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { eyeOffOutline, eyeOutline } from 'ionicons/icons';
import { finalize } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { latin1Validator, notBlankValidator } from '../../../../shared/validators/legacy-text.validator';
import { UserApiService } from '../../data-access/user-api.service';
import type { PerfilAcesso } from '../../models/user-registration';

const NAME_MAX_LENGTH = 15;
const PASSWORD_MAX_LENGTH = 10;

@Component({
  selector: 'app-user-registration-page',
  standalone: true,
  imports: [ReactiveFormsModule, IonButton, IonContent, IonIcon, IonSpinner, AppHeaderComponent],
  templateUrl: './user-registration.page.html',
  styleUrl: './user-registration.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class UserRegistrationPage implements OnInit {
  private readonly api = inject(UserApiService);
  private readonly session = inject(AuthSessionService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);

  readonly nameMaxLength = NAME_MAX_LENGTH;
  readonly passwordMaxLength = PASSWORD_MAX_LENGTH;
  readonly profiles = signal<PerfilAcesso[]>([]);
  readonly loadingProfiles = signal(false);
  readonly profilesError = signal('');
  readonly saving = signal(false);
  readonly showPassword = signal(false);
  readonly errorMessage = signal('');
  readonly form = new FormGroup({
    nome: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, notBlankValidator, Validators.maxLength(NAME_MAX_LENGTH), latin1Validator]
    }),
    senha: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, notBlankValidator, Validators.maxLength(PASSWORD_MAX_LENGTH), latin1Validator]
    }),
    perfil: new FormControl<number | null>(null, { validators: [Validators.required] })
  });

  constructor() {
    addIcons({ eyeOffOutline, eyeOutline });
  }

  ngOnInit(): void {
    if (!this.session.adminCredentials()) {
      this.requireNewLogin();
      return;
    }
    this.loadProfiles();
  }

  loadProfiles(): void {
    this.loadingProfiles.set(true);
    this.profilesError.set('');
    this.api.listarPerfis().pipe(
      finalize(() => this.loadingProfiles.set(false))
    ).subscribe({
      next: (profiles) => this.profiles.set(profiles),
      error: (error: unknown) => this.profilesError.set(
        error instanceof AppError ? error.userMessage : 'Não foi possível carregar os perfis.')
    });
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  save(): void {
    const credentials = this.session.adminCredentials();
    if (!credentials) {
      this.requireNewLogin();
      return;
    }
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }

    const { nome, senha, perfil } = this.form.getRawValue();
    this.saving.set(true);
    this.errorMessage.set('');
    this.api.cadastrar({ nome: nome.trim(), senha, perfil: perfil as number, administrador: credentials }).pipe(
      finalize(() => this.saving.set(false))
    ).subscribe({
      next: () => {
        this.form.reset();
        this.showPassword.set(false);
        void this.notifications.show('Usuário cadastrado com sucesso!', { color: 'success' });
      },
      error: (error: unknown) => this.errorMessage.set(this.messageFor(error))
    });
  }

  private requireNewLogin(): void {
    this.session.end();
    void this.notifications.show('Entre novamente para cadastrar usuários.', { duration: 3200 });
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }

  private messageFor(error: unknown): string {
    if (!(error instanceof AppError)) return 'Não foi possível cadastrar o usuário.';
    switch (error.status) {
      case 400: return 'Confira o nome (até 15 caracteres), a senha (até 10) e o perfil informados.';
      case 401: return 'Não foi possível validar o administrador. Entre novamente para continuar.';
      case 403: return 'Você não tem permissão para cadastrar usuários.';
      case 409: return 'Já existe um usuário com este nome.';
      default: return error.userMessage;
    }
  }
}
