import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { messageOf } from '../core/errors';
import { Reservation } from '../core/models';
import { Session } from '../core/session';
import { Price } from '../shared/price';

@Component({
  selector: 'app-tickets',
  imports: [DatePipe, Price, RouterLink],
  template: `
    <div class="page">
      <header><h1>Mes billets</h1></header>
      @if (list.error(); as e) {
        <div class="empty">
          <p class="error" role="alert">{{ message(e) }}</p>
          <button type="button" (click)="list.reload()">Recharger mes billets</button>
        </div>
      } @else if (list.hasValue()) {
        @if (list.value().length) {
          <div class="table">
            <table>
              <thead><tr><th>Événement</th><th>Date</th><th class="num">Places</th><th class="num">Total</th><th>État</th><th></th></tr></thead>
              <tbody>
                @for (r of list.value(); track r.id) {
                  <tr>
                    <td><strong>{{ r.eventTitle }}</strong><br /><span class="muted">{{ r.location }}</span></td>
                    <td>{{ r.eventDate | date: "d MMM y, HH'h'mm" }}</td>
                    <td class="num">{{ r.quantity }}</td>
                    <td class="num">{{ r.amount | price }}</td>
                    @switch (r.status) {
                      @case ('CONFIRMED') { <td><span class="state good">Confirmé</span></td><td><a class="button small primary" [routerLink]="['/billets', r.id]">Voir le billet</a></td> }
                      @case ('PENDING') { <td><span class="state wait">À payer</span></td><td><a class="button small" [routerLink]="['/paiement', r.id]">Payer</a></td> }
                      @default { <td><span class="state">Annulé</span></td><td></td> }
                    }
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <div class="empty">
            <p>Vous n'avez pas encore de billet.</p>
            <a class="button primary" routerLink="/">Choisir un événement</a>
          </div>
        }
      }
    </div>
  `,
})
export class Tickets {
  private readonly session = inject(Session);
  protected readonly list = httpResource<Reservation[]>(() => `/api/customers/${this.session.userId()}/reservations`);
  protected readonly message = messageOf;
}
