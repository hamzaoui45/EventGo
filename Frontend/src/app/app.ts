import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Session } from './core/session';

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <a class="skip" href="#contenu">Aller au contenu</a>
    <header>
      <a class="brand" routerLink="/">EventGo</a>
      <nav aria-label="Menu principal">
        @if (session.signedIn()) {
          <a routerLink="/billets" routerLinkActive="on">Mes billets</a>
          <a routerLink="/organisateur" routerLinkActive="on">Organiser</a>
          @if (session.admin()) {
            <a routerLink="/admin" routerLinkActive="on">Administration</a>
          }
          <a routerLink="/profil" routerLinkActive="on">{{ session.firstName() || 'Mon profil' }}</a>
          <button type="button" class="link" (click)="session.signOut()">Se déconnecter</button>
        } @else {
          <button type="button" class="link" (click)="session.register()">Créer un compte</button>
          <button type="button" class="primary" (click)="session.signIn()">Se connecter</button>
        }
      </nav>
    </header>
    @if (session.unavailable()) {
      <p class="notice" role="status">La connexion est indisponible pour le moment. Vous pouvez parcourir le programme, puis recharger la page pour vous connecter.</p>
    }
    <main id="contenu"><router-outlet /></main>
  `,
  styles: `
    header { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem 2rem; padding: 1rem var(--gutter); }
    .brand { color: var(--cobalt); font: 900 1.6rem / 1 var(--display); font-variation-settings: 'wdth' 130; text-decoration: none; }
    nav { display: flex; flex-wrap: wrap; align-items: center; gap: 0.25rem 1.25rem; }
    nav a { color: var(--ink); text-decoration: none; padding: 0.4rem 0; border-bottom: 3px solid transparent; }
    nav a:hover, nav a.on { border-color: var(--saffron); }
    .skip { position: absolute; left: -999px; }
    .skip:focus { left: 1rem; top: 1rem; z-index: 2; background: #fff; padding: 0.5rem 1rem; }
    .notice { margin: 0 var(--gutter); }
    main { padding: 1rem var(--gutter) 5rem; }
  `,
})
export class App {
  protected readonly session = inject(Session);
}
