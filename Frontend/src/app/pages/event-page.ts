import { DatePipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { messageOf } from '../core/errors';
import { EventItem, Reservation } from '../core/models';
import { Session } from '../core/session';
import { Poster } from '../shared/poster';
import { Price } from '../shared/price';

@Component({
  selector: 'app-event-page',
  imports: [DatePipe, Poster, Price, RouterLink],
  template: `
    @if (event.error()) {
      <div class="empty">
        <p class="error" role="alert">Cet événement est introuvable ou n'est plus disponible.</p>
        <a class="button" routerLink="/">Voir le programme</a>
      </div>
    } @else if (event.hasValue()) {
      @let e = event.value();
      <article>
        <app-poster [event]="e" />
        <div class="info">
          <h1>{{ e.title }}</h1>
          <p class="when">{{ e.dateTime | date: "EEEE d MMMM y 'à' HH'h'mm" }}<br />{{ e.location }}</p>
          @if (e.description) { <p class="text">{{ e.description }}</p> }
          @if (e.organizerName) { <p class="muted">Organisé par {{ e.organizerName }}</p> }

          @if (e.status === 'SOLD_OUT') {
            <p class="notice">Complet. Des places peuvent revenir si une réservation n'est pas payée.</p>
          } @else if (e.status === 'PUBLISHED') {
            <div class="book">
              <div class="count">
                <span id="places">Places</span>
                <button type="button" aria-label="Une place de moins" [disabled]="quantity() <= 1" (click)="quantity.set(quantity() - 1)">−</button>
                <output aria-labelledby="places">{{ quantity() }}</output>
                <button type="button" aria-label="Une place de plus" [disabled]="quantity() >= max()" (click)="quantity.set(quantity() + 1)">+</button>
              </div>
              <button type="button" class="primary" [disabled]="busy()" (click)="book(e)">
                {{ session.signedIn() ? 'Réserver' : 'Se connecter pour réserver' }}
              </button>
              <strong class="total">{{ e.price * quantity() | price }}</strong>
            </div>
            @if (e.seatsLeft <= 10) { <p class="muted">Il reste {{ e.seatsLeft }} {{ e.seatsLeft > 1 ? 'places' : 'place' }}.</p> }
          } @else {
            <p class="notice">Cet événement n'est pas ouvert à la réservation.</p>
          }
          @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
        </div>
      </article>
    }
  `,
  styles: `
    article { display: grid; grid-template-columns: minmax(0, 27rem) minmax(0, 1fr); gap: 2rem clamp(2rem, 6vw, 6rem); align-items: start; }
    .info { display: grid; gap: 1.5rem; max-width: 40rem; }
    .when { font-size: 1.3rem; line-height: 1.4; }
    .when::first-letter { text-transform: uppercase; }
    .text { max-width: 60ch; }
    .book { display: flex; flex-wrap: wrap; align-items: center; gap: 1rem 1.5rem; padding-top: 1.5rem; border-top: 3px solid var(--ink); }
    .count { display: flex; align-items: center; gap: 0.5rem; }
    .count button { width: 2.6rem; height: 2.6rem; padding: 0; font-size: 1.3rem; }
    output { min-width: 2ch; text-align: center; font: 800 1.5rem / 1 var(--display); }
    .total { font: 800 1.7rem / 1 var(--display); }
    @media (max-width: 48rem) { article { grid-template-columns: 1fr; } app-poster { max-width: 20rem; } }
  `,
})
export class EventPage {
  readonly id = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  protected readonly session = inject(Session);
  protected readonly event = httpResource<EventItem>(() => `/api/events/${this.id()}`);
  protected readonly quantity = signal(1);
  protected readonly max = computed(() => (this.event.hasValue() ? Math.min(10, this.event.value().seatsLeft) : 1));
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected async book(event: EventItem): Promise<void> {
    if (!this.session.signedIn()) {
      return this.session.signIn();
    }
    this.busy.set(true);
    this.error.set('');
    try {
      const r = await firstValueFrom(
        this.http.post<Reservation>('/api/reservations', { eventId: event.id, quantity: this.quantity() }),
      );
      await this.router.navigate(['/paiement', r.id]);
    } catch (e) {
      this.error.set(messageOf(e));
      this.quantity.set(1);
      this.event.reload();
    } finally {
      this.busy.set(false);
    }
  }
}
