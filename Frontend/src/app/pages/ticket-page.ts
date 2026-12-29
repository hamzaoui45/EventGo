import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, input, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { toDataURL } from 'qrcode';
import { EventItem, Reservation, Ticket } from '../core/models';
import { Motif, themeOf } from '../shared/motif';

@Component({
  selector: 'app-ticket-page',
  imports: [DatePipe, Motif, RouterLink],
  template: `
    <div class="page">
      @if (ticket.error()) {
        <div class="empty">
          <p class="error" role="alert">Ce billet est introuvable, ou sa réservation n'est pas encore payée.</p>
          <a class="button" routerLink="/billets">Voir mes billets</a>
        </div>
      } @else if (reservation.hasValue() && ticket.hasValue()) {
        @let r = reservation.value();
        <article [class]="theme()">
          <div class="art">
            <h1>{{ r.eventTitle }}</h1>
            <app-motif [category]="category()" [seed]="r.eventId" [cols]="8" [rows]="3" />
          </div>
          <div class="stub">
            @if (qr.hasValue()) { <img [src]="qr.value()" alt="QR code du billet" width="220" height="220" /> }
            <code>{{ ticket.value().qrCode }}</code>
          </div>
          <dl>
            <div><dt>Date</dt><dd>{{ r.eventDate | date: "EEE d MMMM y, HH'h'mm" }}</dd></div>
            <div><dt>Lieu</dt><dd>{{ r.location }}</dd></div>
            <div><dt>Places</dt><dd>{{ ticket.value().seats }}</dd></div>
          </dl>
        </article>
        <p>Présentez ce code à l'entrée. Il est aussi dans l'email que nous vous avons envoyé.</p>
        <div class="actions no-print">
          <button type="button" class="primary" (click)="print()">Imprimer</button>
          <a routerLink="/billets">Voir tous mes billets</a>
        </div>
      }
    </div>
  `,
  styles: `
    article {
      display: grid; grid-template-columns: minmax(0, 1fr) 17rem; max-width: 60rem; background: var(--poster); color: var(--poster-ink);
      animation: print 0.7s cubic-bezier(0.2, 0.8, 0.2, 1);
    }
    .art { display: grid; grid-template-rows: auto 1fr; min-height: 17rem; }
    h1 { padding: 1.5rem; }
    .stub { grid-column: 2; grid-row: 1 / 3; display: grid; place-content: center; justify-items: center; gap: 0.75rem; padding: 1.5rem 1rem;
      background: #fff; color: var(--ink); border: 2px solid var(--poster); border-left: 4px dotted var(--poster); }
    code { font: 700 1.05rem / 1.2 'Atkinson Hyperlegible', sans-serif; letter-spacing: 0.04em; }
    dl { display: flex; flex-wrap: wrap; gap: 0.75rem 2rem; padding: 1.25rem 1.5rem; }
    dt { opacity: 0.85; }
    dd { font-weight: 700; }
    @keyframes print { from { clip-path: inset(0 100% 0 0); } to { clip-path: inset(0); } }
    @media (max-width: 44rem) {
      article { grid-template-columns: 1fr; }
      .art { min-height: 13rem; }
      .stub { grid-column: 1; grid-row: auto; border-left-width: 2px; border-left-style: solid; border-top: 4px dotted var(--poster); }
    }
    @media print { .no-print { display: none; } article { print-color-adjust: exact; } }
  `,
})
export class TicketPage {
  readonly id = input.required<string>();
  protected readonly reservation = httpResource<Reservation>(() => `/api/reservations/${this.id()}`);
  protected readonly ticket = httpResource<Ticket>(() => `/api/tickets/${this.id()}`);
  private readonly event = httpResource<EventItem>(() =>
    this.reservation.hasValue() ? `/api/events/${this.reservation.value().eventId}` : undefined,
  );
  protected readonly category = computed(() => (this.event.hasValue() ? this.event.value().category : null));
  protected readonly theme = computed(() => themeOf(this.category()));
  protected readonly qr = resource({
    params: () => (this.ticket.hasValue() ? this.ticket.value().qrCode : undefined),
    loader: ({ params }) => toDataURL(params, { width: 440, margin: 1, color: { dark: '#17204d' } }),
  });

  protected print(): void {
    window.print();
  }
}
