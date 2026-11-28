import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { BottomNavigationComponent } from './bottom-navigation.component';

describe('BottomNavigationComponent', () => {
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);

  beforeEach(() => {
    router.navigateByUrl.and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [BottomNavigationComponent],
      providers: [provideIonicAngular(), { provide: Router, useValue: router }]
    });
  });

  afterEach(() => router.navigateByUrl.calls.reset());

  it('exibe somente Início, Scanner e Ajustes, sem o botão Etiquetas', () => {
    const fixture = TestBed.createComponent(BottomNavigationComponent);
    fixture.detectChanges();

    const labels = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button'))
      .map((button) => button.textContent?.trim());
    expect(labels).toEqual(['Início', 'Scanner', 'Ajustes']);
  });

  it('marca o item ativo e navega pelos botões', () => {
    const fixture = TestBed.createComponent(BottomNavigationComponent);
    fixture.componentRef.setInput('active', 'settings');
    fixture.detectChanges();

    const buttons = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button'));
    expect(buttons[2].classList).toContain('active');
    expect(buttons[0].classList).not.toContain('active');

    buttons[0].click();
    buttons[1].click();
    buttons[2].click();
    expect(router.navigateByUrl.calls.allArgs()).toEqual([['/home'], ['/scanner/consulta'], ['/ajustes']]);
  });
});
