import { Routes } from '@angular/router';
import { adminOnly, signedIn } from './core/session';

export const routes: Routes = [
  { path: '', title: 'EventGo', loadComponent: () => import('./pages/catalogue').then((m) => m.Catalogue) },
  { path: 'evenements/:id', title: 'Événement | EventGo', loadComponent: () => import('./pages/event-page').then((m) => m.EventPage) },
  { path: 'paiement/:id', title: 'Paiement | EventGo', canActivate: [signedIn], loadComponent: () => import('./pages/payment-page').then((m) => m.PaymentPage) },
  { path: 'billets', title: 'Mes billets | EventGo', canActivate: [signedIn], loadComponent: () => import('./pages/tickets').then((m) => m.Tickets) },
  { path: 'billets/:id', title: 'Mon billet | EventGo', canActivate: [signedIn], loadComponent: () => import('./pages/ticket-page').then((m) => m.TicketPage) },
  { path: 'profil', title: 'Mon profil | EventGo', canActivate: [signedIn], loadComponent: () => import('./pages/profile').then((m) => m.Profile) },
  { path: 'organisateur', title: 'Mes événements | EventGo', canActivate: [signedIn], loadComponent: () => import('./pages/organizer').then((m) => m.OrganizerPage) },
  { path: 'organisateur/evenement', title: 'Nouvel événement | EventGo', canActivate: [signedIn], loadComponent: () => import('./pages/event-form').then((m) => m.EventForm) },
  { path: 'organisateur/evenement/:id', title: "Modifier l'événement | EventGo", canActivate: [signedIn], loadComponent: () => import('./pages/event-form').then((m) => m.EventForm) },
  { path: 'admin', title: 'Administration | EventGo', canActivate: [signedIn, adminOnly], loadComponent: () => import('./pages/admin').then((m) => m.Admin) },
  { path: '**', redirectTo: '' },
];
