import { TestBed } from '@angular/core/testing';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, throwError } from 'rxjs';
import { SettingsAccessService } from '../../../../core/config/settings-access.service';
import { ConfigurationApiService } from '../../data-access/configuration-api.service';
import { CashierPasswordModalComponent } from './cashier-password-modal.component';

describe('CashierPasswordModalComponent', () => {
  const api = jasmine.createSpyObj<ConfigurationApiService>('api', ['validateCashierPassword']);
  const access = jasmine.createSpyObj<SettingsAccessService>('access', ['unlock']);

  function createModal() {
    const fixture = TestBed.createComponent(CashierPasswordModalComponent);
    fixture.componentRef.setInput('description', 'Informe a senha do caixa.');
    const modal = fixture.componentInstance;
    const confirmed = jasmine.createSpy('confirmed');
    const closed = jasmine.createSpy('closed');
    modal.confirmed.subscribe(confirmed);
    modal.closed.subscribe(closed);
    return { fixture, modal, confirmed, closed };
  }

  beforeEach(() => {
    api.validateCashierPassword.and.returnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [CashierPasswordModalComponent],
      providers: [provideIonicAngular(),
        { provide: ConfigurationApiService, useValue: api },
        { provide: SettingsAccessService, useValue: access }]
    });
  });

  afterEach(() => {
    api.validateCashierPassword.calls.reset();
    access.unlock.calls.reset();
  });

  it('libera o acesso e avisa a confirmação quando a senha estiver correta', () => {
    const { modal, confirmed } = createModal();
    modal.password.setValue('1234');
    modal.validatePassword();
    expect(api.validateCashierPassword).toHaveBeenCalledWith('1234');
    expect(access.unlock).toHaveBeenCalled();
    expect(confirmed).toHaveBeenCalledTimes(1);
  });

  it('não libera acesso com senha vazia ou incorreta', () => {
    const { modal, confirmed } = createModal();
    modal.validatePassword();
    expect(api.validateCashierPassword).not.toHaveBeenCalled();
    expect(modal.password.touched).toBeTrue();

    api.validateCashierPassword.and.returnValue(throwError(() => new Error('inválida')));
    modal.password.setValue('9999');
    modal.validatePassword();
    expect(modal.errorMessage()).toBe('Senha do caixa incorreta.');
    expect(access.unlock).not.toHaveBeenCalled();
    expect(confirmed).not.toHaveBeenCalled();
  });

  it('não valida novamente enquanto envia', () => {
    const { modal } = createModal();
    modal.password.setValue('1234');
    modal.submitting.set(true);
    modal.validatePassword();
    expect(api.validateCashierPassword).not.toHaveBeenCalled();
  });

  it('permite fechar e alternar a visibilidade, mas não fecha durante o envio', () => {
    const { modal, closed } = createModal();
    modal.togglePassword();
    expect(modal.showPassword()).toBeTrue();

    modal.close();
    expect(closed).toHaveBeenCalledTimes(1);

    modal.submitting.set(true);
    modal.close();
    expect(closed).toHaveBeenCalledTimes(1);
  });

  it('exibe a descrição recebida e o ícone escolhido', () => {
    const { fixture } = createModal();
    fixture.componentRef.setInput('icon', 'person-add-outline');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('.password-modal > p')?.textContent).toContain('Informe a senha do caixa.');
    expect(fixture.componentInstance.icon()).toBe('person-add-outline');
    expect(element.querySelector('.modal-icon ion-icon')).not.toBeNull();
  });
});
