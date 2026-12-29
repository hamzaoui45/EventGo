import { DatePipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { messageOf } from '../core/errors';
import { Customer, NotificationItem, Organizer } from '../core/models';

@Component({
  selector: 'app-admin',
  imports: [DatePipe, FormsModule],
  template: `
    <div class="page">
      <header><h1>Administration</h1></header>
      <fieldset class="chips" aria-label="Rubrique">
        @for (t of tabs; track t) {
          <label><input type="radio" name="rubrique" [value]="t" [(ngModel)]="tab" /><span>{{ t }}</span></label>
        }
      </fieldset>
      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      @switch (tab()) {
        @case ('Organisateurs') {
          @if (organizers.error(); as e) { <p class="error" role="alert">{{ message(e) }}</p> }
          @else if (organizers.hasValue()) {
            <div class="table"><table>
              <thead><tr><th>Organisateur</th><th>Activité</th><th>État</th><th></th></tr></thead>
              <tbody>
                @for (o of organizers.value(); track o.id) {
                  <tr>
                    <td><strong>{{ o.displayName }}</strong><br /><span class="muted">{{ o.email }}</span></td>
                    <td>{{ o.description }}</td>
                    @if (o.status === 'APPROVED') {
                      <td><span class="state good">Validé</span></td>
                      <td><button type="button" class="small" (click)="run('organizers/' + o.id + '/suspend')">Suspendre</button></td>
                    } @else {
                      <td><span class="state" [class.wait]="o.status === 'PENDING'" [class.bad]="o.status === 'SUSPENDED'">{{ o.status === 'PENDING' ? 'À valider' : 'Suspendu' }}</span></td>
                      <td><button type="button" class="small primary" (click)="run('organizers/' + o.id + '/approve')">Valider</button></td>
                    }
                  </tr>
                } @empty { <tr><td colspan="4">Aucune demande pour l'instant.</td></tr> }
              </tbody>
            </table></div>
          }
        }
        @case ('Clients') {
          @if (customers.error(); as e) { <p class="error" role="alert">{{ message(e) }}</p> }
          @else if (customers.hasValue()) {
            <div class="table"><table>
              <thead><tr><th>Client</th><th>Email</th><th>État</th><th></th></tr></thead>
              <tbody>
                @for (c of customers.value(); track c.id) {
                  <tr>
                    <td><strong>{{ c.name }}</strong></td>
                    <td>{{ c.email }}</td>
                    @if (c.status === 'ACTIVE') {
                      <td><span class="state good">Actif</span></td>
                      <td><button type="button" class="small" (click)="run('customers/' + c.id + '/block')">Bloquer</button></td>
                    } @else {
                      <td><span class="state bad">Bloqué</span></td>
                      <td><button type="button" class="small" (click)="run('customers/' + c.id + '/unblock')">Débloquer</button></td>
                    }
                  </tr>
                } @empty { <tr><td colspan="4">Aucun client pour l'instant.</td></tr> }
              </tbody>
            </table></div>
          }
        }
        @case ('Emails') {
          @if (emails.error(); as e) { <p class="error" role="alert">{{ message(e) }}</p> }
          @else if (emails.hasValue()) {
            <div class="table"><table>
              <thead><tr><th>Sujet</th><th>Destinataire</th><th>Créé</th><th>État</th><th></th></tr></thead>
              <tbody>
                @for (n of emails.value(); track n.id) {
                  <tr>
                    <td>{{ n.subject }}</td>
                    <td>{{ n.email }}</td>
                    <td>{{ n.createdAt | date: "d MMM, HH'h'mm" }}</td>
                    @switch (n.status) {
                      @case ('SENT') { <td><span class="state good">Envoyé</span></td><td></td> }
                      @case ('FAILED') { <td><span class="state bad" [title]="n.lastError ?? ''">Échec</span></td><td><button type="button" class="small" (click)="run('notifications/' + n.id + '/retry', 'POST')">Renvoyer</button></td> }
                      @default { <td><span class="state wait">En attente</span></td><td></td> }
                    }
                  </tr>
                } @empty { <tr><td colspan="5">Aucun email pour l'instant.</td></tr> }
              </tbody>
            </table></div>
          }
        }
      }
    </div>
  `,
})
export class Admin {
  private readonly http = inject(HttpClient);
  protected readonly tabs = ['Organisateurs', 'Clients', 'Emails'] as const;
  protected readonly tab = signal<(typeof this.tabs)[number]>('Organisateurs');
  protected readonly organizers = httpResource<Organizer[]>(() => (this.tab() === 'Organisateurs' ? '/api/organizers' : undefined));
  protected readonly customers = httpResource<Customer[]>(() => (this.tab() === 'Clients' ? '/api/customers' : undefined));
  protected readonly emails = httpResource<NotificationItem[]>(() => (this.tab() === 'Emails' ? '/api/notifications' : undefined));
  protected readonly error = signal('');
  protected readonly message = messageOf;

  protected async run(path: string, method = 'PATCH'): Promise<void> {
    this.error.set('');
    try {
      await firstValueFrom(this.http.request(method, '/api/' + path));
    } catch (e) {
      this.error.set(messageOf(e));
    }
    this.organizers.reload();
    this.customers.reload();
    this.emails.reload();
  }
}
