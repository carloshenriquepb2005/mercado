import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Selo visual de produto: caixa isométrica nas cores do logo. Puramente decorativo. */
@Component({
  selector: 'app-product-symbol',
  standalone: true,
  templateUrl: './product-symbol.component.html',
  styleUrl: './product-symbol.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductSymbolComponent {
  readonly size = input<'small' | 'medium' | 'large'>('medium');
  readonly variant = input<'brand' | 'neutral'>('neutral');
}
