import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { messageOf } from '../core/errors';
import { CATEGORIES, Customer } from '../core/models';
import { Session } from '../core/session';

@Component({
  selector: 'app-profile',
  imports: [FormsModule],
  template: `
    <div class="page">
      <header><h1>Mon profil</h1></header>
      @if (session.customer(); as c) {
        @if (c.status === 'BLOCKED') { <p class="error">Votre compte est bloqué : vos billets restent valables, mais vous ne pouvez plus réserver.</p> }
        <form class="fields" (ngSubmit)="save(c)">
          <div>
            <strong>{{ c.name }}</strong><br />{{ c.email }}
            <p class="muted">Vos billets sont envoyés à cette adresse.</p>
          </div>
          <div class="pair">
            <label>Téléphone<input name="phone" type="tel" autocomplete="tel" [(ngModel)]="phone" /></label>
            <label>Ville<input name="city" autocomplete="address-level2" [(ngModel)]="city" /></label>
          </div>
          <fieldset class="chips">
            <legend><strong>Ce que vous aimez</strong></legend>
            @for (k of categories; track k) {
              <label><input type="checkbox" [name]="k" [ngModel]="liked().includes(k)" (ngModelChange)="toggle(k)" /><span>{{ k }}</span></label>
            }
          </fieldset>
          @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
          <div class="actions">
            <button class="primary" [disabled]="busy()">Enregistrer</button>
            @if (saved()) { <span role="status">Profil enregistré</span> }
          </div>
        </form>
      } @else {
        <div class="empty">
          <p>Votre profil n'est pas disponible pour le moment.</p>
          <button type="button" (click)="session.loadCustomer()">Recharger mon profil</button>
        </div>
      }
    </div>
  `,
  styles: `legend { margin-bottom: 0.5rem; }`,
})
export class Profile {
  private readonly http = inject(HttpClient);
  protected readonly session = inject(Session);
  protected readonly categories = CATEGORIES;
  protected readonly phone = signal('');
  protected readonly city = signal('');
  protected readonly liked = signal<string[]>([]);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal('');

  constructor() {
    effect(() => {
      const c = this.session.customer();
      this.phone.set(c?.phone ?? '');
      this.city.set(c?.preferences?.city ?? '');
      this.liked.set(c?.preferences?.categories ?? []);
    });
  }

  protected toggle(category: string): void {
    this.liked.update((all) => (all.includes(category) ? all.filter((c) => c !== category) : [...all, category]));
  }

  protected async save(c: Customer): Promise<void> {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set('');
    try {
      const body = { phone: this.phone(), city: this.city(), categories: this.liked() };
      this.session.customer.set(await firstValueFrom(this.http.put<Customer>(`/api/customers/${c.id}`, body)));
      this.saved.set(true);
    } catch (e) {
      this.error.set(messageOf(e));
    } finally {
      this.busy.set(false);
    }
  }
}
