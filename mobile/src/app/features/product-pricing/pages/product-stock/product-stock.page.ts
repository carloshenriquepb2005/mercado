import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import type { OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { IonButton, IonContent } from '@ionic/angular/standalone';
import { finalize } from 'rxjs';
import { AppError } from '../../../../core/http/app-error';
import { BrlCurrencyPipe } from '../../../../shared/pipes/brl-currency.pipe';
import { StockPipe } from '../../../../shared/pipes/stock.pipe';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { ProductSymbolComponent } from '../../../../shared/ui/product-symbol/product-symbol.component';
import { PageStateComponent } from '../../../../shared/ui/page-state/page-state.component';
import { isValidProductCode } from '../../../../shared/utils/product-code.util';
import { ProductChoiceComponent } from '../../components/product-choice/product-choice.component';
import { ProdutoApiService } from '../../data-access/produto-api.service';
import { ambiguousCandidates } from '../../models/produto-ambiguo';
import { productErrorTitle } from '../../models/produto-nao-encontrado';
import type { ProdutoResponse } from '../../models/produto-response';

const ERROR_TITLE = 'Não foi possível consultar o produto';

@Component({
  selector: 'app-product-stock-page',
  standalone: true,
  imports: [IonButton, IonContent, AppHeaderComponent, ProductSymbolComponent,
    BrlCurrencyPipe, StockPipe, PageStateComponent, ProductChoiceComponent],
  templateUrl: './product-stock.page.html',
  styleUrl: './product-stock.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductStockPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly api = inject(ProdutoApiService);

  readonly product = signal<ProdutoResponse | null>(null);
  readonly loading = signal(true);
  readonly errorMessage = signal('');
  readonly errorTitle = signal(ERROR_TITLE);
  /** Produtos ligados ao mesmo código (cadastro duplicado): só exibidos, a correção é na retaguarda. */
  readonly candidates = signal<ProdutoResponse[] | null>(null);
  protected code = '';

  ngOnInit(): void {
    this.code = this.route.snapshot.paramMap.get('codigo') ?? '';
    if (!isValidProductCode(this.code)) {
      this.loading.set(false);
      this.errorMessage.set('O código de barras informado é inválido.');
      return;
    }
    this.loadProduct();
  }

  scanAnother(): void {
    void this.router.navigateByUrl('/scanner/consulta');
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

  private messageFrom(error: unknown): string {
    return error instanceof AppError ? error.userMessage : 'Ocorreu um erro inesperado.';
  }
}
