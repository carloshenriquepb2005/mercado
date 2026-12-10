import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import type { OnInit } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import type { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { IonIcon, IonSpinner } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { closeOutline, eyeOffOutline, eyeOutline } from 'ionicons/icons';
import { finalize } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { AppError } from '../../../../core/http/app-error';
import {
  latin1Validator, noEdgeSpacesValidator, notBlankValidator, optionalNotBlankValidator
} from '../../../../shared/validators/legacy-text.validator';
import { UserApiService } from '../../data-access/user-api.service';
import type { PerfilAcesso, Usuario } from '../../models/user-management';

export const NAME_MAX_LENGTH = 15;
export const PASSWORD_MAX_LENGTH = 10;

/** A confirmação precisa repetir a senha digitada (sem senha nova na edição, não há o que confirmar). */
export const passwordsMatchValidator: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const senha = group.get('senha')?.value as string | undefined;
  const confirmacao = group.get('confirmarSenha')?.value as string | undefined;
  return senha && senha !== confirmacao ? { passwordMismatch: true } : null;
};

export interface UserSavedEvent {
  user: Usuario;
  created: boolean;
}

/**
 * Formulário único de cadastro e edição de usuário, exibido em uma folha inferior.
 * Sem `user` é cadastro; com `user` é edição (nome fixo, senha opcional e perfil).
 */
@Component({
  selector: 'app-user-form-sheet',
  standalone: true,
  imports: [ReactiveFormsModule, IonIcon, IonSpinner],
  templateUrl: './user-form-sheet.component.html',
  styleUrl: './user-form-sheet.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class UserFormSheetComponent implements OnInit {
  private readonly api = inject(UserApiService);
  private readonly session = inject(AuthSessionService);

  readonly user = input<Usuario | null>(null);
  readonly profiles = input.required<PerfilAcesso[]>();
  readonly currentUserCode = input<number | null>(null);
  readonly saved = output<UserSavedEvent>();
  readonly closed = output<void>();
  readonly sessionExpired = output<void>();

  readonly isEdit = computed(() => this.user() !== null);
  readonly isSelf = computed(() => {
    const user = this.user();
    return user !== null && user.codigo === this.currentUserCode();
  });
  readonly nameMaxLength = NAME_MAX_LENGTH;
  readonly passwordMaxLength = PASSWORD_MAX_LENGTH;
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
      validators: [Validators.required, notBlankValidator, Validators.maxLength(PASSWORD_MAX_LENGTH), latin1Validator,
        noEdgeSpacesValidator]
    }),
    confirmarSenha: new FormControl('', { nonNullable: true }),
    perfil: new FormControl<number | null>(null, { validators: [Validators.required] })
  }, { validators: passwordsMatchValidator });

  private readonly passwordText = toSignal(this.form.controls.senha.valueChanges, { initialValue: '' });
  /** No cadastro a confirmação sempre aparece; na edição, só quando uma nova senha é digitada. */
  readonly showConfirmation = computed(() => !this.isEdit() || this.passwordText().length > 0);

  constructor() {
    addIcons({ closeOutline, eyeOffOutline, eyeOutline });
    // Qualquer correção no formulário apaga o erro da tentativa anterior (ex.: "Já existe um usuário...").
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      if (!this.saving()) this.errorMessage.set('');
    });
  }

  /** As senhas não conferem: o aviso aparece ao sair da confirmação ou quando ela já tem o tamanho da senha. */
  passwordMismatch(): boolean {
    const confirmation = this.form.controls.confirmarSenha;
    return this.form.hasError('passwordMismatch')
      && (confirmation.touched || confirmation.value.length >= this.form.controls.senha.value.length);
  }

  ngOnInit(): void {
    const user = this.user();
    if (user === null) return;

    this.form.controls.nome.setValue(user.nome);
    this.form.controls.nome.disable();
    this.form.controls.perfil.setValue(user.perfil);
    if (this.isSelf()) this.form.controls.perfil.disable();
    // Na edição a senha é opcional: vazio mantém a atual.
    this.form.controls.senha.setValidators(
      [optionalNotBlankValidator, Validators.maxLength(PASSWORD_MAX_LENGTH), latin1Validator, noEdgeSpacesValidator]);
    this.form.controls.senha.updateValueAndValidity();
  }

  /** Cadastro: válido basta. Edição: precisa estar válido e ter algo alterado. */
  canSubmit(): boolean {
    if (this.saving() || this.form.invalid) return false;
    const user = this.user();
    if (user === null) return true;
    const { senha, perfil } = this.form.getRawValue();
    return senha.length > 0 || perfil !== user.perfil;
  }

  close(): void {
    if (!this.saving()) this.closed.emit();
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  save(): void {
    const credentials = this.session.adminCredentials();
    if (!credentials) {
      this.sessionExpired.emit();
      return;
    }
    if (!this.canSubmit()) {
      this.form.markAllAsTouched();
      return;
    }

    const { nome, senha, perfil } = this.form.getRawValue();
    const user = this.user();
    const perfilId = perfil as number;
    this.saving.set(true);
    this.errorMessage.set('');
    const request = user === null
      ? this.api.cadastrar({ nome: nome.trim(), senha, perfil: perfilId, administrador: credentials })
      : this.api.editar(user.codigo, { senha, perfil: perfilId, administrador: credentials });
    request.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (savedUser) => {
        if (user !== null && senha.length > 0 && this.isSelf()) this.session.updateAdminPassword(senha);
        this.saved.emit({ user: savedUser, created: user === null });
      },
      error: (error: unknown) => this.errorMessage.set(this.messageFor(error))
    });
  }

  private messageFor(error: unknown): string {
    const fallback = this.isEdit() ? 'Não foi possível salvar as alterações.' : 'Não foi possível cadastrar o usuário.';
    if (!(error instanceof AppError)) return fallback;
    switch (error.status) {
      case 400: return 'Confira o nome (até 15 caracteres), a senha (até 10) e o perfil informados.';
      case 401: return 'Não foi possível validar o administrador. Entre novamente para continuar.';
      case 403: return this.isEdit()
        ? 'Você não tem permissão para alterar este usuário.'
        : 'Você não tem permissão para cadastrar usuários.';
      case 404: return 'Usuário não encontrado. Feche esta janela e atualize a lista.';
      case 409: return 'Já existe um usuário com este nome.';
      default: return error.userMessage;
    }
  }
}
