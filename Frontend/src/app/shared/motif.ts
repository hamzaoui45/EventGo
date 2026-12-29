import { Component, computed, input } from '@angular/core';

interface Tile {
  transform: string;
  shape: string;
  color: number;
}

// Un carreau par catégorie, dessiné sur 10 x 10. Posé et tourné comme un zellige.
const SHAPES: Record<string, string[]> = {
  Musique: ['M0 10A10 10 0 0 1 10 0V3A7 7 0 0 0 3 10ZM6 10A4 4 0 0 1 10 6V10Z'],
  Théâtre: ['M0 0H10A5 5 0 0 1 0 0ZM0 5H10A5 5 0 0 1 0 5Z'],
  Cinéma: ['M0 0H10V4H0ZM1 6H4V9H1ZM6 6H9V9H6Z', 'M0 0L10 5L0 10Z'],
  Sport: ['M0 0H4L10 10H6Z', 'M0 0H10L0 10Z'],
  Atelier: ['M0 0H6V4H10V10H4V6H0Z'],
  Festival: ['M5 0L6.5 3.5L10 5L6.5 6.5L5 10L3.5 6.5L0 5L3.5 3.5Z', 'M5 1A4 4 0 1 1 5 9A4 4 0 1 1 5 1Z'],
};

/** Motif géométrique propre à chaque événement : même id, même dessin. */
@Component({
  selector: 'app-motif',
  template: `
    <svg [attr.viewBox]="'0 0 ' + cols() * 10 + ' ' + rows() * 10" preserveAspectRatio="xMidYMax slice" aria-hidden="true">
      @for (tile of tiles(); track $index) {
        <path [attr.d]="tile.shape" [attr.transform]="tile.transform" [style.fill]="'var(--tile-' + tile.color + ')'" />
      }
    </svg>
  `,
  styles: `
    :host, svg { display: block; width: 100%; height: 100%; }
  `,
})
export class Motif {
  readonly category = input<string | null>(null);
  readonly seed = input.required<number>();
  readonly cols = input(5);
  readonly rows = input(4);

  protected readonly tiles = computed<Tile[]>(() => {
    const shapes = SHAPES[this.category() ?? ''] ?? SHAPES['Atelier'];
    let state = this.seed() * 7919 + 17;
    const pick = (n: number) => {
      state = (state * 48271) % 2147483647;
      return state % n;
    };
    return Array.from({ length: this.cols() * this.rows() }, (_, i) => ({
      shape: shapes[pick(shapes.length)],
      color: pick(5) === 0 ? 2 : 1,
      transform: `translate(${(i % this.cols()) * 10} ${Math.floor(i / this.cols()) * 10}) rotate(${pick(4) * 90} 5 5)`,
    }));
  });
}

/** Classe CSS qui donne ses couleurs à une affiche. */
export function themeOf(category: string | null): string {
  const known = Object.keys(SHAPES).indexOf(category ?? '');
  return 'theme-' + (known === -1 ? 4 : known);
}
