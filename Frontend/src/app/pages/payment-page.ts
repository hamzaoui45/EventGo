import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { messageOf } from '../core/errors';
import { Payment, Reservation } from '../core/models';
import { Price } from '../shared/price';

/** Banque simulée : aucun numéro de carte n'est demandé. */
@Component({
  selector: 'app-payment-page',
  imports: [DatePipe, Price, RouterLink],
  template: `
    <div class="page">
      @if (reservation(); as r) {
        @if (r.status === 'CANCELLED') {
          <header>
            <h1>{{ payment()?.status === 'EXPIRED' ? 'Le délai est dépassé' : "Le paiement n'a pas abouti" }}</h1>
            <p>Vos places pour {{ r.eventTitle }} ont été remises en vente. Rien n'a été débité.</p>
          </header>
          <div class="actions">
            <a class="button primary" [routerLink]="['/evenements', r.eventId]">Réserver à nouveau</a>
            <a routerLink="/">Voir le programme</a>
          </div>
        } @else {
          <header><h1>Payer votre réservation</h1></header>
          <dl>
            <div><dt>Événement</dt><dd>{{ r.eventTitle }}</dd></div>
            <div><dt>Date</dt><dd>{{ r.eventDate | date: "EEEE d MMMM y 'à' HH'h'mm" }}</dd></div>
            <div><dt>Lieu</dt><dd>{{ r.location }}</dd></div>
            <div><dt>Places</dt><dd>{{ r.quantity }}</dd></div>
            <div class="total"><dt>Total</dt><dd>{{ r.amount | price }}</dd></div>
          </dl>
          @if (sent()) {
            <p class="notice" role="status">Réponse de la banque reçue. Votre réservation se met à jour.</p>
          } @else if (payment()) {
            <p>Vos places sont gardées encore <strong class="time">{{ left() }}</strong>.</p>
            <div class="actions">
              <button type="button" class="primary" [disabled]="busy()" (click)="answer('confirm')">{{ r.amount ? 'Payer ' + (r.amount | price) : 'Confirmer' }}</button>
              <button type="button" [disabled]="busy()" (click)="answer('fail')">Simuler un refus</button>
            </div>
            <p class="muted">Paiement de démonstration : aucune carte n'est demandée et rien n'est débité.</p>
          } @else {
            <p class="notice" role="status">Le paiement n'est pas encore prêt. Vos places sont gardées et cette page se met à jour seule.</p>
          }
        }
      }
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </div>
  `,
  styles: `
    dl { max-width: 38rem; }
    dl div { display: grid; grid-template-columns: 8rem 1fr; padding: 0.6rem 0; border-bottom: 1px solid var(--line); }
    dt { color: var(--muted); }
    .total { border: 0; border-top: 3px solid var(--ink); font: 800 1.7rem / 1.2 var(--display); }
    .total dt { color: inherit; }
    .time { font-variant-numeric: tabular-nums; }
  `,
})
export class PaymentPage implements OnInit {
  readonly id = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly now = signal(Date.now());
  protected readonly reservation = signal<Reservation | null>(null);
  protected readonly payment = signal<Payment | null>(null);
  protected readonly busy = signal(false);
  protected readonly sent = signal(false);
  protected readonly error = signal('');
  protected readonly left = computed(() => {
    const seconds = Math.max(0, Math.floor((Date.parse(this.payment()!.expiresAt) - this.now()) / 1000));
    return `${Math.floor(seconds / 60)} min ${String(seconds % 60).padStart(2, '0')} s`;
  });

  constructor() {
    const clock = setInterval(() => this.now.set(Date.now()), 1000);
    const poll = setInterval(() => this.refresh(), 1500);
    inject(DestroyRef).onDestroy(() => {
      clearInterval(clock);
      clearInterval(poll);
    });
  }

  ngOnInit(): void {
    this.refresh();
  }

  protected async answer(result: 'confirm' | 'fail'): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.http.patch(`/api/payments/${this.payment()!.id}/${result}`, null));
      this.sent.set(true);
    } catch (e) {
      this.error.set(messageOf(e));
    } finally {
      this.busy.set(false);
    }
  }

  /** La confirmation arrive par RabbitMQ : la page suit la réservation jusqu'à son résultat. */
  private async refresh(): Promise<void> {
    if (this.reservation()?.status === 'CANCELLED') {
      return;
    }
    try {
      const r = await firstValueFrom(this.http.get<Reservation>(`/api/reservations/${this.id()}`));
      if (r.status === 'CONFIRMED') {
        await this.router.navigate(['/billets', r.id], { replaceUrl: true });
        return;
      }
      if (r.paymentId && (!this.payment() || r.status === 'CANCELLED')) {
        this.payment.set(await firstValueFrom(this.http.get<Payment>(`/api/payments/${r.paymentId}`)));
      }
      this.reservation.set(r);
    } catch (e) {
      if (!this.reservation()) {
        this.error.set(messageOf(e));
      }
    }
  }
}
