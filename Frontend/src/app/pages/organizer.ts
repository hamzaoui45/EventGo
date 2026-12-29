import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse, httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { messageOf } from '../core/errors';
import { EventItem, EventSales, Organizer } from '../core/models';
import { Price } from '../shared/price';

@Component({
  selector: 'app-organizer',
  imports: [DatePipe, FormsModule, Price, RouterLink],
  template: `
    <div class="page">
      @if (missing()) {
        <header>
          <h1>Proposer vos événements</h1>
          <p>Présentez-vous. Notre équipe valide chaque organisateur, puis vous pouvez publier et suivre vos ventes.</p>
        </header>
        <form class="fields" (ngSubmit)="apply()" #f="ngForm">
          <label>Nom affiché au public<input name="displayName" required maxlength="100" [(ngModel)]="displayName" /></label>
          <label>Votre activité<textarea name="description" rows="4" maxlength="1000" [(ngModel)]="description"></textarea></label>
          <div class="actions"><button class="primary" [disabled]="f.invalid || busy()">Envoyer ma demande</button></div>
        </form>
      } @else if (me.error(); as e) {
        <div class="empty"><p class="error" role="alert">{{ message(e) }}</p><button type="button" (click)="me.reload()">Recharger</button></div>
      } @else if (me.hasValue()) {
        @let o = me.value();
        <header class="head">
          <h1>{{ o.displayName }}</h1>
          @if (o.status === 'APPROVED') { <a class="button primary" routerLink="/organisateur/evenement">Créer un événement</a> }
        </header>
        @if (o.status === 'PENDING') {
          <p class="notice">Votre demande est en cours de validation. Vous recevrez un email à {{ o.email }} dès qu'elle sera acceptée.</p>
        } @else {
          @if (o.status === 'SUSPENDED') { <p class="error">Votre profil est suspendu : vous ne pouvez plus créer ni publier d'événement.</p> }
          @if (events.error(); as e) {
            <div class="empty"><p class="error" role="alert">{{ message(e) }}</p><button type="button" (click)="events.reload()">Recharger mes événements</button></div>
          } @else if (events.hasValue() && events.value().length) {
            @if (sales.error()) { <p class="notice">Les ventes sont indisponibles pour le moment.</p> }
            <div class="table">
              <table>
                <thead><tr><th>Événement</th><th>Date</th><th>État</th><th class="num">Vendues</th><th class="num">Recette</th><th></th></tr></thead>
                <tbody>
                  @for (e of events.value(); track e.id) {
                    <tr>
                      <td><strong>{{ e.title }}</strong><br /><span class="muted">{{ e.location }}</span></td>
                      <td>{{ e.dateTime | date: "d MMM y, HH'h'mm" }}</td>
                      <td>
                        @switch (e.status) {
                          @case ('DRAFT') { <span class="state wait">Brouillon</span> }
                          @case ('PUBLISHED') { <span class="state good">Publié</span> }
                          @case ('SOLD_OUT') { <span class="state">Complet</span> }
                          @default { <span class="state">Annulé</span> }
                        }
                      </td>
                      <td class="num">{{ sold().get(e.id)?.seatsSold ?? '–' }} / {{ e.capacity }}</td>
                      <td class="num">{{ sold().has(e.id) ? (sold().get(e.id)!.revenue | price: '0 DT') : '–' }}</td>
                      <td>
                        <div class="actions">
                          <a class="button small" [routerLink]="['/organisateur/evenement', e.id]">Modifier</a>
                          @if (e.status === 'DRAFT') { <button type="button" class="small primary" [disabled]="busy()" (click)="publish(e)">Publier</button> }
                        </div>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else if (events.hasValue()) {
            <p>Vous n'avez pas encore d'événement. Créez-en un, relisez-le, puis publiez-le.</p>
          }
        }
      }
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
    </div>
  `,
  styles: `.head { grid-template-columns: 1fr auto; align-items: end; max-width: none !important; } @media (max-width: 40rem) { .head { grid-template-columns: 1fr; justify-items: start; } }`,
})
export class OrganizerPage {
  private readonly http = inject(HttpClient);
  protected readonly me = httpResource<Organizer>(() => '/api/organizers/me');
  private readonly id = computed(() => (this.me.hasValue() ? this.me.value().id : undefined));
  protected readonly events = httpResource<EventItem[]>(() => (this.id() ? `/api/organizers/${this.id()}/events` : undefined));
  protected readonly sales = httpResource<EventSales[]>(() => (this.id() ? `/api/organizers/${this.id()}/stats` : undefined));
  protected readonly sold = computed(() => new Map(this.sales.hasValue() ? this.sales.value().map((s) => [s.eventId, s]) : []));
  protected readonly missing = computed(() => {
    const e = this.me.error();
    return e instanceof HttpErrorResponse && e.status === 404;
  });
  protected readonly displayName = signal('');
  protected readonly description = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly message = messageOf;

  protected apply(): Promise<void> {
    return this.run(async () => {
      await firstValueFrom(this.http.post('/api/organizers', { displayName: this.displayName(), description: this.description() }));
      this.me.reload();
    });
  }

  protected publish(event: EventItem): Promise<void> {
    return this.run(async () => {
      await firstValueFrom(this.http.patch(`/api/events/${event.id}/publish`, null));
      this.events.reload();
    });
  }

  private async run(action: () => Promise<void>): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      await action();
    } catch (e) {
      this.error.set(messageOf(e));
    } finally {
      this.busy.set(false);
    }
  }
}
