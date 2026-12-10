import { Pipe, type PipeTransform } from '@angular/core';
import { formatStock } from '../utils/stock-format.util';

/** Estoque no formato brasileiro, com até três casas (ex.: 12,642). */
@Pipe({ name: 'stock', standalone: true })
export class StockPipe implements PipeTransform {
  transform(value: number): string {
    return formatStock(value);
  }
}
