import { TestBed } from '@angular/core/testing';
import { ProductSymbolComponent } from './product-symbol.component';

describe('ProductSymbolComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ProductSymbolComponent] });
  });

  it('renderiza a caixa de produto como elemento decorativo', () => {
    const fixture = TestBed.createComponent(ProductSymbolComponent);
    fixture.detectChanges();

    const symbol = fixture.nativeElement.querySelector('.product-symbol') as HTMLElement;
    expect(symbol.getAttribute('aria-hidden')).toBe('true');
    expect(symbol.querySelectorAll('svg path').length).toBe(5);
  });

  it('aplica tamanho e variante informados', () => {
    const fixture = TestBed.createComponent(ProductSymbolComponent);
    fixture.componentRef.setInput('size', 'small');
    fixture.componentRef.setInput('variant', 'brand');
    fixture.detectChanges();

    const symbol = fixture.nativeElement.querySelector('.product-symbol') as HTMLElement;
    expect(symbol.classList).toContain('small');
    expect(symbol.classList).toContain('brand');
  });
});
