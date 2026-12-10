import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { BrlCurrencyPipe } from '../../../../shared/pipes/brl-currency.pipe';
import { ProductSymbolComponent } from '../../../../shared/ui/product-symbol/product-symbol.component';
import type { ProdutoResponse } from '../../models/produto-response';

/**
 * Lista os produtos ligados ao mesmo código (cadastro duplicado no sistema principal) para o usuário
 * escolher o que corresponde à embalagem em mãos.
 */
@Component({
  selector: 'app-product-choice',
  standalone: true,
  imports: [BrlCurrencyPipe, ProductSymbolComponent],
  templateUrl: './product-choice.component.html',
  styleUrl: './product-choice.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductChoiceComponent {
  readonly code = input.required<string>();
  readonly products = input.required<ProdutoResponse[]>();
  readonly chosen = output<ProdutoResponse>();
  readonly cancelled = output<void>();
}
