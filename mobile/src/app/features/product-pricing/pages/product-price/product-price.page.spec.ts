import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, NavigationEnd, Router } from '@angular/router';
import { provideIonicAngular } from '@ionic/angular/standalone';
import { of, Subject, throwError } from 'rxjs';
import { AppError } from '../../../../core/http/app-error';
import { ProdutoApiService } from '../../data-access/produto-api.service';
import type { ProdutoResponse } from '../../models/produto-response';
import { ProductPricePage } from './product-price.page';

describe('ProductPricePage', () => {
  const product: ProdutoResponse = {
    id: 15,
    codigoBarras: '00123',
    descricao: 'Produto',
    unidade: 'UN',
    precoVenda: 9.5,
    precoCusto: 6.9,
    codigoNcm: '12345678',
    estoqueAtual: 10
  };
  const api = jasmine.createSpyObj<ProdutoApiService>('api', ['buscarPorCodigo', 'atualizarPreco']);
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);

  beforeEach(() => {
    Object.defineProperty(router, 'events', { value: of(new NavigationEnd(1, '/produto/00123', '/produto/00123')), configurable: true });
    api.buscarPorCodigo.and.returnValue(of(product));
    api.atualizarPreco.and.returnValue(of(undefined));
    router.navigateByUrl.and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [ProductPricePage],
      providers: [provideIonicAngular(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ codigo: '00123' }) } } },
        { provide: ProdutoApiService, useValue: api },
        { provide: Router, useValue: router }]
    });
  });

  afterEach(() => {
    api.buscarPorCodigo.calls.reset();
    api.atualizarPreco.calls.reset();
    router.navigateByUrl.calls.reset();
  });

  it('consulta usando o código da rota e encerra loading', () => {
    const fixture = TestBed.createComponent(ProductPricePage);
    fixture.detectChanges();
    expect(api.buscarPorCodigo).toHaveBeenCalledWith('00123');
    expect(fixture.componentInstance.product()?.id).toBe(15);
    expect(fixture.componentInstance.loading()).toBeFalse();
  });

  it('valida o preço, atualiza pelo ID correto e segue para a tela de Sucesso', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.ngOnInit();
    page.form.controls.novoPreco.setValue('10,50');
    page.save();
    expect(api.atualizarPreco).toHaveBeenCalledOnceWith(15, 10.5, 9.5);
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith('/sucesso');
  });

  it('bloqueia envio duplo enquanto a primeira requisição está ativa', () => {
    const pending = new Subject<void>();
    api.atualizarPreco.and.returnValue(pending);
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.ngOnInit();
    page.form.controls.novoPreco.setValue('10');
    page.save();
    page.save();
    expect(api.atualizarPreco).toHaveBeenCalledTimes(1);
    pending.error(new AppError(503, 'Servidor indisponível.'));
    expect(page.errorMessage()).toBe('Servidor indisponível.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('não envia formulário inválido', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.ngOnInit();
    page.form.controls.novoPreco.setValue('0');
    page.save();
    expect(api.atualizarPreco).not.toHaveBeenCalled();
  });

  it('avisa e bloqueia o envio quando o novo preço é igual ao preço atual', () => {
    const fixture = TestBed.createComponent(ProductPricePage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const element = fixture.nativeElement as HTMLElement;
    const saveButton = (): HTMLIonButtonElement => element.querySelector('ion-button.primary-action') as HTMLIonButtonElement;

    page.formatPrice('950');
    fixture.detectChanges();

    expect(page.form.controls.novoPreco.value).toBe('9,50');
    expect(page.samePrice()).toBeTrue();
    expect(element.querySelector('.same-price-warning')?.textContent).toContain('igual ao preço atual');
    expect(saveButton().disabled).toBeTrue();

    page.save();
    expect(api.atualizarPreco).not.toHaveBeenCalled();
  });

  it('libera o envio e remove o aviso quando o preço digitado passa a ser diferente', () => {
    const fixture = TestBed.createComponent(ProductPricePage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const element = fixture.nativeElement as HTMLElement;

    page.formatPrice('950');
    fixture.detectChanges();
    expect(page.samePrice()).toBeTrue();

    page.formatPrice('9501');
    fixture.detectChanges();

    expect(page.form.controls.novoPreco.value).toBe('95,01');
    expect(page.samePrice()).toBeFalse();
    expect(element.querySelector('.same-price-warning')).toBeNull();
    expect((element.querySelector('ion-button.primary-action') as HTMLIonButtonElement).disabled).toBeFalse();
  });

  it('compara o preço em centavos, aceitando o mesmo valor escrito de formas diferentes', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.ngOnInit();

    for (const typed of ['9,50', '9.50', '9,5']) {
      page.form.controls.novoPreco.setValue(typed);
      expect(page.samePrice()).withContext(typed).toBeTrue();
    }
    page.form.controls.novoPreco.setValue('9,51');
    expect(page.samePrice()).toBeFalse();
  });

  it('não avisa com o campo vazio, com valor inválido ou sem produto carregado', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    expect(page.samePrice()).toBeFalse();

    page.ngOnInit();
    expect(page.samePrice()).toBeFalse();
    page.form.controls.novoPreco.setValue('0');
    expect(page.samePrice()).toBeFalse();
    page.form.controls.novoPreco.setValue('abc');
    expect(page.samePrice()).toBeFalse();
  });

  it('não avisa quando o produto não tem preço atual', () => {
    api.buscarPorCodigo.and.returnValue(of({ ...product, precoVenda: null } as unknown as ProdutoResponse));
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.ngOnInit();
    page.form.controls.novoPreco.setValue('9,50');

    expect(page.samePrice()).toBeFalse();
  });

  it('formata os dígitos como preço com duas casas decimais fixas', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.formatPrice('1');
    expect(page.form.controls.novoPreco.value).toBe('0,01');
    page.formatPrice('0,012');
    expect(page.form.controls.novoPreco.value).toBe('0,12');
    page.formatPrice('0,123');
    expect(page.form.controls.novoPreco.value).toBe('1,23');
    page.formatPrice('1,234');
    expect(page.form.controls.novoPreco.value).toBe('12,34');
  });

  it('permite apagar, ignora caracteres e limita a oito casas inteiras', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.formatPrice('R$ 12,34');
    expect(page.form.controls.novoPreco.value).toBe('12,34');
    page.formatPrice('12,3');
    expect(page.form.controls.novoPreco.value).toBe('1,23');
    page.formatPrice('0,0');
    expect(page.form.controls.novoPreco.value).toBe('');
    page.formatPrice('1234567890123');
    expect(page.form.controls.novoPreco.value).toBe('12345678,90');
  });

  it('quando outra pessoa mudou o preço, mostra o aviso e o preço atual sem apagar o valor digitado', () => {
    api.atualizarPreco.and.returnValue(throwError(() => new AppError(409,
      'O preço deste produto foi alterado por outra pessoa enquanto você editava.', 'PRECO_ALTERADO')));
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.ngOnInit();
    api.buscarPorCodigo.and.returnValue(of({ ...product, precoVenda: 12 }));
    page.form.controls.novoPreco.setValue('10,50');

    page.save();

    expect(api.buscarPorCodigo).toHaveBeenCalledWith('00123', 15);
    expect(page.product()?.precoVenda).toBe(12);
    expect(page.form.controls.novoPreco.value).toBe('10,50');
    expect(page.errorMessage()).toContain('alterado por outra pessoa');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('no sucesso, o preço anterior é o preço exibido (confirmado pela API)', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.ngOnInit();
    api.buscarPorCodigo.and.returnValue(of({ ...product, precoVenda: 12 }));
    api.atualizarPreco.and.returnValue(throwError(() => new AppError(409, 'Alterado.', 'PRECO_ALTERADO')));
    page.form.controls.novoPreco.setValue('10,50');
    page.save();

    api.atualizarPreco.and.returnValue(of(undefined));
    page.save();

    expect(api.atualizarPreco.calls.mostRecent().args).toEqual([15, 10.5, 12]);
    expect(router.navigateByUrl).toHaveBeenCalledOnceWith('/sucesso');
  });

  it('mostra os produtos do código ambíguo sem permitir escolher nenhum', () => {
    const other = { ...product, id: 16, descricao: 'Outro produto' };
    api.buscarPorCodigo.and.returnValue(throwError(() => new AppError(409, 'Vários produtos.', 'PRODUTO_AMBIGUO',
      { code: 'PRODUTO_AMBIGUO', produtos: [product, other] })));
    const fixture = TestBed.createComponent(ProductPricePage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const element = fixture.nativeElement as HTMLElement;

    expect(page.candidates()?.map((candidate) => candidate.id)).toEqual([15, 16]);
    expect(page.errorMessage()).toBe('');
    expect(element.querySelectorAll('app-product-choice .option').length).toBe(2);
    expect(element.querySelectorAll('app-product-choice button.option').length).toBe(0);
    expect(element.querySelector('app-product-choice .app-alert--critical')?.textContent)
      .toContain('Avise o responsável pelo cadastro para corrigir este produto na retaguarda.');
    expect(api.buscarPorCodigo).toHaveBeenCalledTimes(1);
  });

  it('usa o título "Produto não encontrado" no erro 404 de produto', () => {
    api.buscarPorCodigo.and.returnValue(throwError(() => new AppError(404, 'Verifique os dados e tente novamente.',
      'PRODUTO_NAO_ENCONTRADO')));
    const fixture = TestBed.createComponent(ProductPricePage);
    fixture.detectChanges();
    expect(fixture.componentInstance.errorTitle()).toBe('Produto não encontrado');
    expect(fixture.componentInstance.errorMessage()).toBe('Verifique os dados e tente novamente.');
  });

  it('mantém o título padrão nos demais erros', () => {
    api.buscarPorCodigo.and.returnValue(throwError(() => new AppError(503, 'Servidor indisponível.')));
    const fixture = TestBed.createComponent(ProductPricePage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    expect(page.errorMessage()).toBe('Servidor indisponível.');
    expect(page.errorTitle()).toBe('Não foi possível abrir o produto');
  });

  it('cancela e volta ao scanner', () => {
    const page = TestBed.createComponent(ProductPricePage).componentInstance;
    page.cancel();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/scanner/alteracao');
  });
});
