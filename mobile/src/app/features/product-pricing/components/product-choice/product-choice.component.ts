import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { IonIcon } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { warning } from 'ionicons/icons';
import { BrlCurrencyPipe } from '../../../../shared/pipes/brl-currency.pipe';
import { ProductSymbolComponent } from '../../../../shared/ui/product-symbol/product-symbol.component';
import type { ProdutoResponse } from '../../models/produto-response';

/**
 * Mostra, somente para consulta, os produtos ligados ao mesmo código (cadastro duplicado no sistema
 * principal). O app nunca escolhe nem deixa escolher: o cadastro precisa ser corrigido na retaguarda.
 */
@Component({
  selector: 'app-product-choice',
  standalone: true,
  imports: [BrlCurrencyPipe, IonIcon, ProductSymbolComponent],
  templateUrl: './product-choice.component.html',
  styleUrl: './product-choice.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductChoiceComponent {
  readonly code = input.required<string>();
  readonly products = input.required<ProdutoResponse[]>();
  readonly cancelled = output<void>();

  constructor() {
    addIcons({ warning });
  }
}
