import { TestBed } from '@angular/core/testing';
import { provideIonicAngular } from '@ionic/angular/standalone';
import type { ProdutoResponse } from '../../models/produto-response';
import { ProductChoiceComponent } from './product-choice.component';

const produto = (id: number, descricao: string, precoVenda: number | null): ProdutoResponse => ({
  id, descricao, codigoBarras: '7891000100103', precoVenda, estoqueAtual: 1, unidade: 'UN'
} as ProdutoResponse);

describe('ProductChoiceComponent', () => {
  const create = () => {
    TestBed.configureTestingModule({ imports: [ProductChoiceComponent], providers: [provideIonicAngular()] });
    const fixture = TestBed.createComponent(ProductChoiceComponent);
    fixture.componentRef.setInput('code', '7891000100103');
    fixture.componentRef.setInput('products', [produto(1, 'Arroz tipo 1', 5.5), produto(2, 'Arroz tipo 2', null)]);
    fixture.detectChanges();
    return fixture;
  };

  it('explica o conflito do código com o texto combinado', () => {
    const text = (create().nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
    expect(text).toContain('O código informado 7891000100103 está cadastrado como produto similar, '
      + 'mas ligado a dois produtos principais diferentes. Veja os produtos cadastrados:');
  });

  it('lista os produtos sem torná-los clicáveis', () => {
    const element = create().nativeElement as HTMLElement;
    const items = element.querySelectorAll('li.option');
    expect(items.length).toBe(2);
    expect(items[0].textContent).toContain('Arroz tipo 1');
    expect(items[1].textContent).toContain('—');
    expect(element.querySelectorAll('button.option').length).toBe(0);
    expect(element.querySelectorAll('ul button').length).toBe(0);
  });

  it('mostra o aviso vermelho para corrigir o cadastro na retaguarda', () => {
    const notice = (create().nativeElement as HTMLElement).querySelector('.notice') as HTMLElement;
    expect(notice.classList).toContain('app-alert--critical');
    expect(notice.getAttribute('role')).toBe('alert');
    expect(notice.textContent).toContain('Avise o responsável pelo cadastro para corrigir este produto na retaguarda.');
  });

  it('volta ao scanner pelo botão', () => {
    const fixture = create();
    let cancelled = 0;
    fixture.componentInstance.cancelled.subscribe(() => cancelled++);
    ((fixture.nativeElement as HTMLElement).querySelector('button.app-btn') as HTMLButtonElement).click();
    expect(cancelled).toBe(1);
  });
});
