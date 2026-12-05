import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { IonContent, IonIcon, IonSpinner } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import {
  alertCircleOutline, checkmarkCircle, keyOutline, refreshOutline, shieldCheckmarkOutline, timeOutline
} from 'ionicons/icons';
import { finalize } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { isCnpjComplete, maskCnpjInput } from '../../../../core/license/cnpj.util';
import { LicenseApiService } from '../../../../core/license/license-api.service';
import type { LicenseSituation, LicenseStatus } from '../../../../core/license/license-status';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';

const TITLES: Readonly<Record<LicenseSituation, string>> = {
  ATIVA: 'Licença ativa',
  NAO_ATIVADA: 'Licença não ativada',
  EXPIRADA: 'Licença expirada',
  REVOGADA: 'Licença bloqueada',
  RENOVACAO_PENDENTE: 'Confirmação pendente',
  RELOGIO_INCONSISTENTE: 'Relógio do servidor incorreto',
  INVALIDA: 'Licença inválida'
};

/** Situações em que o administrador pode (re)ativar o teste nesta tela. */
const ACTIVATABLE: ReadonlySet<LicenseSituation> = new Set(['NAO_ATIVADA', 'INVALIDA']);

function errorMessage(error: unknown, fallback: string): string {
  return error instanceof AppError ? error.userMessage : fallback;
}

@Component({
  selector: 'app-license-page',
  standalone: true,
  imports: [ReactiveFormsModule, IonContent, IonIcon, IonSpinner, AppHeaderComponent],
  templateUrl: './license.page.html',
  styleUrl: './license.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class LicensePage implements OnInit {
  private readonly api = inject(LicenseApiService);
  private readonly router = inject(Router);
  private readonly session = inject(AuthSessionService);
  private readonly notifications = inject(NotificationService);

  readonly status = signal<LicenseStatus | null>(null);
  readonly loading = signal(true);
  readonly loadError = signal<string | null>(null);
  readonly submitting = signal(false);
  readonly syncing = signal(false);
  readonly formError = signal<string | null>(null);
  readonly showPassword = signal(false);

  readonly form = new FormGroup({
    cnpj: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    email: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email] }),
    username: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required] })
  });

  readonly title = computed(() => {
    const status = this.status();
    if (!status) return 'Licença';
    if (status.situacao === 'ATIVA' && status.tipo === 'TESTE') return 'Período de teste ativo';
    if (status.situacao === 'EXPIRADA' && status.tipo === 'TESTE') return 'Período de teste encerrado';
    return TITLES[status.situacao];
  });
  readonly canActivate = computed(() => {
    const status = this.status();
    return status !== null && ACTIVATABLE.has(status.situacao);
  });
  readonly canSync = computed(() => {
    const status = this.status();
    return status !== null && status.situacao !== 'NAO_ATIVADA';
  });
  readonly backHref = computed(() =>
    this.status()?.ativa && this.session.isAuthenticated() ? '/menu' : null);

  constructor() {
    addIcons({ alertCircleOutline, checkmarkCircle, keyOutline, refreshOutline, shieldCheckmarkOutline, timeOutline });
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api.status().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: (status) => this.status.set(status),
      error: (error: unknown) =>
        this.loadError.set(errorMessage(error, 'Não foi possível consultar a licença do servidor.'))
    });
  }

  updateCnpj(event: Event): void {
    const input = event.target as HTMLInputElement;
    const masked = maskCnpjInput(input.value);
    input.value = masked;
    this.form.controls.cnpj.setValue(masked);
  }

  togglePassword(): void {
    this.showPassword.update((value) => !value);
  }

  activate(): void {
    if (this.submitting()) return;
    this.form.markAllAsTouched();
    const value = this.form.getRawValue();
    if (this.form.invalid || !isCnpjComplete(value.cnpj)) {
      this.formError.set('Preencha o CNPJ completo, um e-mail válido e as credenciais do administrador.');
      return;
    }
    this.formError.set(null);
    this.submitting.set(true);
    this.api.activateTrial({
      cnpj: value.cnpj,
      email: value.email.trim(),
      administrador: { username: value.username.trim(), password: value.password }
    }).pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: (status) => {
        this.status.set(status);
        this.form.controls.password.reset();
        if (status.ativa) {
          void this.notifications.show('Licença ativada com sucesso!', { color: 'success' });
        }
      },
      error: (error: unknown) =>
        this.formError.set(errorMessage(error, 'Não foi possível ativar a licença.'))
    });
  }

  sync(): void {
    if (this.syncing()) return;
    this.syncing.set(true);
    this.api.sync().pipe(finalize(() => this.syncing.set(false))).subscribe({
      next: (status) => {
        this.status.set(status);
        void this.notifications.show(status.ativa ? 'Licença confirmada.' : status.mensagem,
          { color: status.ativa ? 'success' : 'danger' });
      },
      error: (error: unknown) => void this.notifications.show(
        errorMessage(error, 'Não foi possível confirmar a licença.'), { color: 'danger' })
    });
  }

  async continue(): Promise<void> {
    await this.router.navigateByUrl(this.session.isAuthenticated() ? '/home' : '/login', { replaceUrl: true });
  }

  formatDate(value: string | null): string {
    if (!value) return '—';
    const date = new Date(value);
    return Number.isNaN(date.getTime())
      ? '—'
      : date.toLocaleDateString('pt-BR', { timeZone: 'America/Sao_Paulo' });
  }

  formatCnpj(value: string | null): string {
    return value ? maskCnpjInput(value) : '—';
  }
}
