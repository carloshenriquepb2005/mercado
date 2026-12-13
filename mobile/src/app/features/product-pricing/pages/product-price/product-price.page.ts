import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import {
  IonButton,
  IonContent,
  IonInput,
  IonSpinner,
} from '@ionic/angular/standalone';
import { finalize } from 'rxjs';
import { AppError } from '../../../../core/http/app-error';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { PageStateComponent } from '../../../../shared/ui/page-state/page-state.component';
import { isValidProductCode } from '../../../../shared/utils/product-code.util';
import { maskPriceDigits, parseDecimal } from '../../../../shared/utils/price-mask.util';
import { priceValidator } from '../../../../shared/validators/price.validator';
import { ProductCardComponent } from '../../components/product-card/product-card.component';
import { ProductChoiceComponent } from '../../components/product-choice/product-choice.component';
import { ProdutoApiService } from '../../data-access/produto-api.service';
import { ambiguousCandidates } from '../../models/produto-ambiguo';
import { productErrorTitle } from '../../models/produto-nao-encontrado';
import type { ProdutoResponse } from '../../models/produto-response';
import { PricingSuccessStore } from '../../state/pricing-success.store';

const ERROR_TITLE = 'Não foi possível abrir o produto';

/** Compara valores monetários em centavos inteiros, sem erro de ponto flutuante. */
const toCents = (value: number): number => Math.round(value * 100);

@Component({
  selector: 'app-product-price-page',
  standalone: true,
  imports: [ReactiveFormsModule, IonButton, IonContent, IonInput, IonSpinner,
    AppHeaderComponent, PageStateComponent, ProductCardComponent, ProductChoiceComponent],
  templateUrl: './product-price.page.html',
  styleUrl: './product-price.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductPricePage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly api = inject(ProdutoApiService);
  private readonly pricingSuccess = inject(PricingSuccessStore);

  readonly product = signal<ProdutoResponse | null>(null);
  readonly loading = signal(true);
  readonly saving = signal(false);
  /** Recarregando o preço atual depois que outra pessoa o alterou. */
  readonly refreshing = signal(false);
  readonly errorMessage = signal('');
  readonly errorTitle = signal(ERROR_TITLE);
  /** Produtos ligados ao mesmo código (cadastro duplicado): só exibidos, a correção é na retaguarda. */
  readonly candidates = signal<ProdutoResponse[] | null>(null);
  protected code = '';

  readonly form = new FormGroup({
    novoPreco: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, priceValidator]
    })
  });

  private readonly priceText = toSignal(this.form.controls.novoPreco.valueChanges, { initialValue: '' });

  /** O novo preço digitado é igual ao preço atual: nada mudaria, então o envio fica bloqueado. */
  readonly samePrice = computed(() => {
    const product = this.product();
    const raw = this.priceText();
    if (!product || typeof product.precoVenda !== 'number' || !raw || priceValidator(this.form.controls.novoPreco)) {
      return false;
    }
    return toCents(parseDecimal(raw)) === toCents(product.precoVenda);
  });

  ngOnInit(): void {
    this.code = this.route.snapshot.paramMap.get('codigo') ?? '';
    if (!isValidProductCode(this.code)) {
      this.loading.set(false);
      this.errorMessage.set('O código de barras informado é inválido.');
      return;
    }
    this.loadProduct();
  }

  formatPrice(rawValue: string | null | undefined): void {
    if (this.saving()) return;

    this.form.controls.novoPreco.setValue(maskPriceDigits(rawValue));
  }

  save(): void {
    const product = this.product();
    if (!product || this.form.invalid || this.saving() || this.refreshing() || this.samePrice()) {
      this.form.markAllAsTouched();
      return;
    }

    const newPrice = Number(this.form.controls.novoPreco.value.replace(',', '.'));
    this.saving.set(true);
    this.errorMessage.set('');
    // O preço exibido vai junto: se outra pessoa o mudou nesse meio tempo, nada é gravado (409).
    this.api.atualizarPreco(product.id, newPrice, product.precoVenda ?? null).pipe(
      finalize(() => this.saving.set(false))
    ).subscribe({
      next: () => this.showSuccess(product, newPrice),
      error: (error: unknown) => {
        if (error instanceof AppError && error.code === 'PRECO_ALTERADO') {
          this.reloadCurrentPrice(product.id, error.userMessage);
          return;
        }
        this.errorMessage.set(this.messageFrom(error));
      }
    });
  }

  cancel(): void {
    void this.router.navigateByUrl('/scanner/alteracao');
  }

  private loadProduct(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.errorTitle.set(ERROR_TITLE);
    this.api.buscarPorCodigo(this.code).pipe(
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: (product) => this.product.set(product),
      error: (error: unknown) => {
        const candidates = ambiguousCandidates(error);
        if (candidates) this.candidates.set(candidates);
        else {
          this.errorMessage.set(this.messageFrom(error));
          this.errorTitle.set(productErrorTitle(error, ERROR_TITLE));
        }
      }
    });
  }

  /** Mostra o preço que a outra pessoa gravou, sem apagar o valor digitado, para o usuário conferir. */
  private reloadCurrentPrice(productId: number, message: string): void {
    this.refreshing.set(true);
    this.api.buscarPorCodigo(this.code, productId).pipe(
      finalize(() => this.refreshing.set(false))
    ).subscribe({
      next: (product) => {
        this.product.set(product);
        this.errorMessage.set(message);
      },
      error: () => this.errorMessage.set(
        `${message} Não foi possível carregar o preço atual: volte ao scanner e abra o produto de novo.`)
    });
  }

  /** O preço anterior é o exibido ao usuário, que a API confirmou ser o gravado antes da alteração. */
  private showSuccess(product: ProdutoResponse, newPrice: number): void {
    this.pricingSuccess.set({
      description: product.descricao,
      barcode: product.codigoBarras,
      previousPrice: product.precoVenda,
      newPrice
    });
    void this.router.navigateByUrl('/sucesso');
  }

  private messageFrom(error: unknown): string {
    return error instanceof AppError ? error.userMessage : 'Ocorreu um erro inesperado.';
  }
}
