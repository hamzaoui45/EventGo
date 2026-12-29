import { Pipe, PipeTransform } from '@angular/core';

/** Dinars : 45 DT, 12,500 DT, Gratuit. */
@Pipe({ name: 'price' })
export class Price implements PipeTransform {
  transform(value: number, free = 'Gratuit'): string {
    if (value === 0) {
      return free;
    }
    const digits = Number.isInteger(value) ? 0 : 3;
    return value.toLocaleString('fr-FR', { minimumFractionDigits: digits, maximumFractionDigits: digits }) + ' DT';
  }
}
