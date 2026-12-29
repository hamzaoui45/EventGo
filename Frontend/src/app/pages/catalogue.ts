import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { messageOf } from '../core/errors';
import { EventItem } from '../core/models';
import { filterEvents } from './filter-events';
import { Poster } from '../shared/poster';
import { Price } from '../shared/price';

@Component({
  selector: 'app-catalogue',
  imports: [DatePipe, FormsModule, Poster, Price, RouterLink],
  template: `
    <div class="page">
      <header class="top">
        <h1>On sort quand&nbsp;?</h1>
        <label class="search">
          Chercher
          <input type="search" [(ngModel)]="text" placeholder="Un titre, une ville, une salle" />
        </label>
        <fieldset class="chips">
          <legend class="sr">Catégorie</legend>
          @for (c of categories(); track c) {
            <label><input type="radio" name="categorie" [value]="c" [(ngModel)]="category" /><span>{{ c || 'Tout' }}</span></label>
          }
        </fieldset>
      </header>

      @if (events.error(); as e) {
        <div class="empty">
          <p class="error" role="alert">{{ message(e) }}</p>
          <button type="button" (click)="events.reload()">Recharger le programme</button>
        </div>
      } @else if (events.hasValue()) {
        <ul class="wall">
          @for (e of shown(); track e.id) {
            <li>
              <a [routerLink]="['/evenements', e.id]">
                <app-poster [event]="e" />
                <span class="caption">
                  <span>{{ e.location }}</span>
                  <span class="line">
                    <span>{{ e.dateTime | date: "EEEE à HH'h'mm" }}</span>
                    <b>{{ e.status === 'SOLD_OUT' ? 'Complet' : (e.price | price) }}</b>
                  </span>
                  @if (e.status !== 'SOLD_OUT' && e.seatsLeft <= 10) {
                    <span class="last">Plus que {{ e.seatsLeft }} {{ e.seatsLeft > 1 ? 'places' : 'place' }}</span>
                  }
                </span>
              </a>
            </li>
          } @empty {
            <li class="empty none">
              @if (events.value().length) {
                <p>Aucun événement ne correspond à cette recherche.</p>
                <button type="button" (click)="reset()">Voir tout le programme</button>
              } @else {
                <p>Aucun événement à venir pour l'instant.</p>
                <a class="button" routerLink="/organisateur">Proposer un événement</a>
              }
            </li>
          }
        </ul>
      } @else {
        <p class="muted" role="status">Chargement du programme</p>
      }
    </div>
  `,
  styles: `
    .top { grid-template-columns: minmax(0, 1fr) minmax(0, 22rem); align-items: end; gap: 1.25rem 3rem; max-width: none !important; }
    .chips { grid-column: 1 / -1; }
    .sr { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
    .wall { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 15rem), 1fr)); gap: 2.25rem 1.25rem; list-style: none; }
    a:not(.button) { display: grid; gap: 0.75rem; color: inherit; text-decoration: none; }
    app-poster { transition: transform 0.18s ease-out; }
    a:hover app-poster { transform: rotate(-1.2deg); }
    .caption { display: grid; }
    .line { display: flex; justify-content: space-between; gap: 1rem; }
    .last { color: var(--bougainvillea); font-weight: 700; }
    .none { grid-column: 1 / -1; }
    @media (min-width: 62rem) {
      .wall { grid-template-columns: repeat(4, 1fr); }
      .wall li:first-child:not(.none) { grid-column: span 2; grid-row: span 2; }
    }
    @media (max-width: 40rem) { .top { grid-template-columns: 1fr; } }
  `,
})
export class Catalogue {
  protected readonly events = httpResource<EventItem[]>(() => '/api/events');
  protected readonly text = signal('');
  protected readonly category = signal('');
  protected readonly message = messageOf;
  protected readonly categories = computed(() => {
    const used = this.events.hasValue() ? this.events.value().map((e) => e.category ?? '') : [];
    return ['', ...[...new Set(used.filter(Boolean))].sort((a, b) => a.localeCompare(b, 'fr'))];
  });
  protected readonly shown = computed(() =>
    this.events.hasValue() ? filterEvents(this.events.value(), this.text(), this.category()) : [],
  );

  protected reset(): void {
    this.text.set('');
    this.category.set('');
  }
}
