import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toSignal } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { messageOf } from '../core/errors';
import { CATEGORIES, EventItem } from '../core/models';
import { Poster } from '../shared/poster';

@Component({
  selector: 'app-event-form',
  imports: [Poster, ReactiveFormsModule, RouterLink],
  template: `
    <div class="page">
      <header><h1>{{ id() ? "Modifier l'événement" : 'Nouvel événement' }}</h1></header>
      @if (existing.error()) {
        <p class="error" role="alert">Cet événement est introuvable.</p>
      } @else {
        <div class="two">
          <form class="fields" [formGroup]="form" (ngSubmit)="save()">
            <label>Titre<input formControlName="title" maxlength="200" /></label>
            <label>Description<textarea formControlName="description" rows="4" maxlength="2000"></textarea></label>
            <div class="pair">
              <label>Catégorie
                <select formControlName="category">@for (c of categories; track c) { <option>{{ c }}</option> }</select>
              </label>
              <label>Date et heure<input type="datetime-local" formControlName="dateTime" [min]="now" /></label>
            </div>
            <label>Lieu<input formControlName="location" maxlength="200" placeholder="Salle, ville" /></label>
            <div class="pair">
              <label>Prix d'une place, en dinars<input type="number" min="0" step="0.5" formControlName="price" /></label>
              <label>Nombre de places<input type="number" min="1" step="1" formControlName="capacity" /></label>
            </div>
            @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
            <div class="actions">
              <button class="primary" [disabled]="form.invalid || busy()">{{ id() ? 'Enregistrer' : 'Enregistrer le brouillon' }}</button>
              <a routerLink="/organisateur">Annuler</a>
            </div>
          </form>
          <aside aria-label="Aperçu de l'affiche"><app-poster [event]="preview()" /></aside>
        </div>
      }
    </div>
  `,
  styles: `
    .two { display: grid; grid-template-columns: minmax(0, 38rem) minmax(0, 20rem); gap: 2rem clamp(2rem, 6vw, 6rem); align-items: start; }
    @media (max-width: 56rem) { .two { grid-template-columns: 1fr; } aside { max-width: 16rem; } }
  `,
})
export class EventForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  protected readonly categories = CATEGORIES;
  protected readonly now = localInput(new Date());
  protected readonly existing = httpResource<EventItem>(() => (this.id() ? `/api/events/${this.id()}` : undefined));
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly form = inject(FormBuilder).nonNullable.group({
    title: ['', Validators.required],
    description: [''],
    category: [CATEGORIES[0] as string],
    location: ['', Validators.required],
    dateTime: ['', Validators.required],
    price: [0, [Validators.required, Validators.min(0)]],
    capacity: [100, [Validators.required, Validators.min(1)]],
  });
  private readonly values = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });
  protected readonly preview = computed(() => {
    const v = this.values();
    return {
      ...v,
      id: Number(this.id() ?? 1),
      title: v.title || "Titre de l'événement",
      dateTime: v.dateTime || this.now,
    } as EventItem;
  });

  constructor() {
    effect(() => {
      if (this.existing.hasValue()) {
        const e = this.existing.value();
        this.form.patchValue({ ...e, description: e.description ?? '', category: e.category ?? CATEGORIES[0], dateTime: e.dateTime.slice(0, 16) });
      }
    });
  }

  protected async save(): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    const body = this.form.getRawValue();
    try {
      await firstValueFrom(this.id() ? this.http.put(`/api/events/${this.id()}`, body) : this.http.post('/api/events', body));
      await this.router.navigate(['/organisateur']);
    } catch (e) {
      this.error.set(messageOf(e));
    } finally {
      this.busy.set(false);
    }
  }
}

function localInput(date: Date): string {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}
