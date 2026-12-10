import { TestBed } from '@angular/core/testing';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, throwError } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { AppError } from '../../../../core/http/app-error';
import { UserApiService } from '../../data-access/user-api.service';
import type { Usuario } from '../../models/user-management';
import { UserFormSheetComponent } from './user-form-sheet.component';
import type { UserSavedEvent } from './user-form-sheet.component';

describe('UserFormSheetComponent', () => {
  const api = jasmine.createSpyObj<UserApiService>('api', ['cadastrar', 'editar']);
  const session = jasmine.createSpyObj<AuthSessionService>('session', ['adminCredentials', 'updateAdminPassword']);
  const credentials = { username: 'ADMIN', password: 'segredo' };
  const profiles = [{ id: 1, descricao: 'Usuário' }, { id: 2, descricao: 'Gerencial' }, { id: 3, descricao: 'Admin' }];
  const ana: Usuario = { codigo: 7, nome: 'ANA', perfil: 1 };
  const admin: Usuario = { codigo: 1, nome: 'ADMIN', perfil: 3 };

  function createSheet(user: Usuario | null = null, currentUserCode: number | null = 1) {
    const fixture = TestBed.createComponent(UserFormSheetComponent);
    fixture.componentRef.setInput('user', user);
    fixture.componentRef.setInput('profiles', profiles);
    fixture.componentRef.setInput('currentUserCode', currentUserCode);
    const sheet = fixture.componentInstance;
    const saved = jasmine.createSpy<(event: UserSavedEvent) => void>('saved');
    const closed = jasmine.createSpy('closed');
    const sessionExpired = jasmine.createSpy('sessionExpired');
    sheet.saved.subscribe(saved);
    sheet.closed.subscribe(closed);
    sheet.sessionExpired.subscribe(sessionExpired);
    fixture.detectChanges();
    return { fixture, sheet, saved, closed, sessionExpired };
  }

  beforeEach(() => {
    api.cadastrar.and.returnValue(of({ codigo: 60, nome: 'MARIA', perfil: 1 }));
    api.editar.and.returnValue(of({ codigo: 7, nome: 'ANA', perfil: 2 }));
    session.adminCredentials.and.returnValue(credentials);
    TestBed.configureTestingModule({
      imports: [UserFormSheetComponent],
      providers: [provideIonicAngular(),
        { provide: UserApiService, useValue: api },
        { provide: AuthSessionService, useValue: session }]
    });
  });

  afterEach(() => {
    for (const spy of [api.cadastrar, api.editar, session.adminCredentials, session.updateAdminPassword]) {
      spy.calls.reset();
    }
  });

  describe('cadastro', () => {
    it('exibe o formulário vazio e só habilita o botão com dados válidos', () => {
      const { fixture, sheet } = createSheet();
      const element = fixture.nativeElement as HTMLElement;
      expect(element.querySelector('h2')?.textContent).toContain('Novo usuário');
      expect(sheet.isEdit()).toBeFalse();
      expect(sheet.canSubmit()).toBeFalse();
      expect(element.querySelector('.submit-button')?.textContent).toContain('Cadastrar usuário');

      sheet.form.setValue({ nome: 'Maria', senha: '1234', confirmarSenha: '1234', perfil: 1 });
      expect(sheet.canSubmit()).toBeTrue();
    });

    it('cadastra com as credenciais do administrador e avisa o sucesso', () => {
      const { sheet, saved } = createSheet();
      sheet.form.setValue({ nome: '  Maria ', senha: '1234', confirmarSenha: '1234', perfil: 1 });
      sheet.save();

      expect(api.cadastrar).toHaveBeenCalledWith({
        nome: 'Maria', senha: '1234', perfil: 1, administrador: credentials
      });
      expect(saved).toHaveBeenCalledOnceWith({ user: { codigo: 60, nome: 'MARIA', perfil: 1 }, created: true });
      expect(sheet.saving()).toBeFalse();
      expect(session.updateAdminPassword).not.toHaveBeenCalled();
    });

    it('valida nome, senha e perfil no cliente', () => {
      const { sheet } = createSheet();
      sheet.save();
      expect(api.cadastrar).not.toHaveBeenCalled();
      expect(sheet.form.controls.nome.touched).toBeTrue();

      sheet.form.setValue({ nome: '1234567890123456', senha: '12345678901', confirmarSenha: '12345678901', perfil: 1 });
      expect(sheet.form.controls.nome.hasError('maxlength')).toBeTrue();
      expect(sheet.form.controls.senha.hasError('maxlength')).toBeTrue();

      sheet.form.setValue({ nome: 'Maria 😀', senha: '   ', confirmarSenha: '   ', perfil: 1 });
      expect(sheet.form.controls.nome.hasError('latin1')).toBeTrue();
      expect(sheet.form.controls.senha.hasError('blank')).toBeTrue();
      sheet.save();
      expect(api.cadastrar).not.toHaveBeenCalled();
    });

    it('exige a confirmação igual à senha antes de cadastrar', () => {
      const { fixture, sheet } = createSheet();
      const element = fixture.nativeElement as HTMLElement;
      expect(element.querySelector('#user-password-confirmation')).not.toBeNull();

      sheet.form.setValue({ nome: 'Maria', senha: 'Abc1', confirmarSenha: 'abc1', perfil: 1 });
      sheet.form.controls.confirmarSenha.markAsTouched();
      fixture.detectChanges();

      expect(sheet.canSubmit()).toBeFalse();
      expect(sheet.passwordMismatch()).toBeTrue();
      expect(element.textContent).toContain('As senhas não conferem.');
      sheet.save();
      expect(api.cadastrar).not.toHaveBeenCalled();

      sheet.form.controls.confirmarSenha.setValue('Abc1');
      expect(sheet.canSubmit()).toBeTrue();
      sheet.save();
      expect(api.cadastrar).toHaveBeenCalledWith({ nome: 'Maria', senha: 'Abc1', perfil: 1, administrador: credentials });
    });

    it('recusa senha que começa ou termina com espaço', () => {
      const { sheet } = createSheet();
      for (const invalid of ['abc ', ' abc']) {
        sheet.form.setValue({ nome: 'Maria', senha: invalid, confirmarSenha: invalid, perfil: 1 });
        expect(sheet.form.controls.senha.hasError('edgeSpaces')).withContext(invalid).toBeTrue();
        expect(sheet.canSubmit()).toBeFalse();
      }
      sheet.form.setValue({ nome: 'Maria', senha: 'a b', confirmarSenha: 'a b', perfil: 1 });
      expect(sheet.canSubmit()).toBeTrue();
    });

    it('apaga o erro do servidor quando o usuário corrige o formulário', () => {
      const { sheet } = createSheet();
      sheet.form.setValue({ nome: 'Maria', senha: '1234', confirmarSenha: '1234', perfil: 1 });
      api.cadastrar.and.returnValue(throwError(() => new AppError(409, 'x')));
      sheet.save();
      expect(sheet.errorMessage()).toBe('Já existe um usuário com este nome.');

      sheet.form.controls.nome.setValue('Maria2');
      expect(sheet.errorMessage()).toBe('');
    });

    it('mostra erro por status e mantém o formulário preenchido', () => {
      const { sheet } = createSheet();
      sheet.form.setValue({ nome: 'Maria', senha: '1234', confirmarSenha: '1234', perfil: 1 });
      const cases: [number, string][] = [
        [400, 'Confira o nome (até 15 caracteres), a senha (até 10) e o perfil informados.'],
        [401, 'Não foi possível validar o administrador. Entre novamente para continuar.'],
        [403, 'Você não tem permissão para cadastrar usuários.'],
        [404, 'Usuário não encontrado. Feche esta janela e atualize a lista.'],
        [409, 'Já existe um usuário com este nome.'],
        [503, 'Servidor ou banco de dados indisponível.']
      ];
      for (const [status, message] of cases) {
        api.cadastrar.and.returnValue(throwError(() => new AppError(status, 'Servidor ou banco de dados indisponível.')));
        sheet.save();
        expect(sheet.errorMessage()).toBe(message);
        expect(sheet.form.controls.nome.value).toBe('Maria');
      }

      api.cadastrar.and.returnValue(throwError(() => new Error('falha')));
      sheet.save();
      expect(sheet.errorMessage()).toBe('Não foi possível cadastrar o usuário.');
    });
  });

  describe('edição', () => {
    it('trava o nome, torna a senha opcional e só habilita com alteração', () => {
      const { fixture, sheet } = createSheet(ana);
      const element = fixture.nativeElement as HTMLElement;
      expect(element.querySelector('h2')?.textContent).toContain('Editar usuário');
      expect(element.querySelector('.submit-button')?.textContent).toContain('Salvar alterações');
      expect(sheet.form.controls.nome.disabled).toBeTrue();
      expect(sheet.form.getRawValue()).toEqual({ nome: 'ANA', senha: '', confirmarSenha: '', perfil: 1 });
      expect(sheet.form.controls.perfil.enabled).toBeTrue();
      expect(sheet.canSubmit()).toBeFalse();

      sheet.form.controls.perfil.setValue(2);
      expect(sheet.canSubmit()).toBeTrue();
      sheet.form.controls.perfil.setValue(1);
      expect(sheet.canSubmit()).toBeFalse();

      sheet.form.controls.senha.setValue('nova');
      sheet.form.controls.confirmarSenha.setValue('nova');
      expect(sheet.canSubmit()).toBeTrue();
    });

    it('só pede a confirmação quando uma nova senha é digitada, e exige que confira', () => {
      const { fixture, sheet } = createSheet(ana);
      const element = fixture.nativeElement as HTMLElement;
      expect(element.querySelector('#user-password-confirmation')).toBeNull();

      sheet.form.controls.senha.setValue('nova');
      fixture.detectChanges();
      expect(element.querySelector('#user-password-confirmation')).not.toBeNull();
      expect(sheet.canSubmit()).toBeFalse();

      sheet.form.controls.confirmarSenha.setValue('Nova');
      expect(sheet.passwordMismatch()).toBeTrue();
      expect(sheet.canSubmit()).toBeFalse();

      sheet.form.controls.confirmarSenha.setValue('nova');
      expect(sheet.canSubmit()).toBeTrue();
    });

    it('recusa senha só com espaços, grande ou fora do latin1', () => {
      const { sheet } = createSheet(ana);
      for (const invalid of ['   ', '12345678901', 'abc😀']) {
        sheet.form.controls.senha.setValue(invalid);
        expect(sheet.canSubmit()).toBeFalse();
      }
    });

    it('envia senha e perfil pelo código do usuário', () => {
      const { sheet, saved } = createSheet(ana);
      sheet.form.controls.senha.setValue('nova');
      sheet.form.controls.confirmarSenha.setValue('nova');
      sheet.form.controls.perfil.setValue(2);
      sheet.save();

      expect(api.editar).toHaveBeenCalledWith(7, { senha: 'nova', perfil: 2, administrador: credentials });
      expect(saved).toHaveBeenCalledOnceWith({ user: { codigo: 7, nome: 'ANA', perfil: 2 }, created: false });
      expect(session.updateAdminPassword).not.toHaveBeenCalled();
    });

    it('envia a senha vazia quando o usuário só mudou o perfil', () => {
      const { sheet } = createSheet(ana);
      sheet.form.controls.perfil.setValue(3);
      sheet.save();

      expect(api.editar).toHaveBeenCalledWith(7, { senha: '', perfil: 3, administrador: credentials });
    });

    it('não envia quando nada mudou', () => {
      const { sheet } = createSheet(ana);
      sheet.save();
      expect(api.editar).not.toHaveBeenCalled();
    });

    it('trava o próprio perfil e atualiza a senha em memória ao trocar a própria senha', () => {
      const { fixture, sheet } = createSheet(admin, 1);
      expect(sheet.isSelf()).toBeTrue();
      expect(sheet.form.controls.perfil.disabled).toBeTrue();
      expect((fixture.nativeElement as HTMLElement).textContent).toContain('Você não pode alterar o próprio perfil.');
      expect(sheet.canSubmit()).toBeFalse();

      api.editar.and.returnValue(of({ codigo: 1, nome: 'ADMIN', perfil: 3 }));
      sheet.form.controls.senha.setValue('nova');
      sheet.form.controls.confirmarSenha.setValue('nova');
      sheet.save();

      expect(api.editar).toHaveBeenCalledWith(1, { senha: 'nova', perfil: 3, administrador: credentials });
      expect(session.updateAdminPassword).toHaveBeenCalledOnceWith('nova');
    });

    it('não atualiza a senha em memória ao editar outro usuário', () => {
      const { sheet } = createSheet(ana, 1);
      expect(sheet.isSelf()).toBeFalse();
      sheet.form.controls.senha.setValue('nova');
      sheet.form.controls.confirmarSenha.setValue('nova');
      sheet.save();
      expect(session.updateAdminPassword).not.toHaveBeenCalled();
    });

    it('mostra a mensagem de edição para falhas', () => {
      const { sheet } = createSheet(ana);
      sheet.form.controls.senha.setValue('nova');
      sheet.form.controls.confirmarSenha.setValue('nova');

      api.editar.and.returnValue(throwError(() => new AppError(403, 'x')));
      sheet.save();
      expect(sheet.errorMessage()).toBe('Você não tem permissão para alterar este usuário.');

      api.editar.and.returnValue(throwError(() => new Error('falha')));
      sheet.save();
      expect(sheet.errorMessage()).toBe('Não foi possível salvar as alterações.');
    });
  });

  it('avisa quando a senha do administrador não está mais em memória', () => {
    session.adminCredentials.and.returnValue(null);
    const { sheet, sessionExpired } = createSheet();
    sheet.form.setValue({ nome: 'Maria', senha: '1234', confirmarSenha: '1234', perfil: 1 });
    sheet.save();

    expect(sessionExpired).toHaveBeenCalledTimes(1);
    expect(api.cadastrar).not.toHaveBeenCalled();
  });

  it('fecha, exceto durante o envio, e alterna a visibilidade da senha', () => {
    const { sheet, closed } = createSheet();
    sheet.togglePassword();
    expect(sheet.showPassword()).toBeTrue();

    sheet.close();
    expect(closed).toHaveBeenCalledTimes(1);

    sheet.saving.set(true);
    sheet.close();
    expect(closed).toHaveBeenCalledTimes(1);
  });
});
