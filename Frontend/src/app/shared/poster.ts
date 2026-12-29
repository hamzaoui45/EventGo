import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { EventItem } from '../core/models';
import { Motif, themeOf } from './motif';

/** Affiche d'un événement. Le titre s'élargit ou se resserre pour remplir la largeur. */
@Component({
  selector: 'app-poster',
  imports: [DatePipe, Motif],
  template: `
    <div class="poster" [class]="theme()">
      <strong class="title" [style.--wdth]="width()">{{ event().title }}</strong>
      <app-motif [category]="event().category" [seed]="event().id" />
      <span class="date">
        <b>{{ event().dateTime | date: 'd' }}</b>
        {{ event().dateTime | date: 'MMMM' }}
      </span>
    </div>
  `,
  styles: `
    :host { display: block; container-type: inline-size; }
    .poster {
      position: relative; display: flex; flex-direction: column; aspect-ratio: 3 / 4; overflow: hidden;
      background: var(--poster); color: var(--poster-ink);
    }
    .title {
      padding: 6cqi 6cqi 5cqi; font: 800 14.5cqi / 0.95 var(--display); font-variation-settings: 'wdth' var(--wdth);
      letter-spacing: -0.01em; text-wrap: balance; hyphens: auto; overflow-wrap: break-word;
    }
    app-motif { flex: 1; min-height: 0; }
    .date {
      position: absolute; left: 0; bottom: 0; display: flex; align-items: baseline; gap: 0.35em;
      padding: 2.5cqi 5cqi 2.5cqi 6cqi; background: var(--poster); font: 700 6.5cqi / 1 var(--display);
    }
    .date b { font-size: 15cqi; font-weight: 900; }
  `,
})
export class Poster {
  readonly event = input.required<EventItem>();
  protected readonly theme = computed(() => themeOf(this.event().category));
  protected readonly width = computed(() => {
    const longest = Math.max(...this.event().title.split(/\s+/).map((w) => w.length));
    return Math.round(Math.min(130, Math.max(60, 150 - longest * 7.5)));
  });
}
