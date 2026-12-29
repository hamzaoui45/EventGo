import { HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn } from '@angular/router';
import Keycloak from 'keycloak-js';
import { firstValueFrom, from, switchMap } from 'rxjs';
import { Customer } from './models';

/** La personne connectée. Keycloak garde l'identité, customer-service garde le profil. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);
  private readonly keycloak = new Keycloak({ url: 'http://localhost:9080', realm: 'eventgo', clientId: 'eventgo-web' });

  readonly signedIn = signal(false);
  readonly unavailable = signal(false);
  readonly customer = signal<Customer | null>(null);
  readonly userId = computed(() => (this.signedIn() ? this.keycloak.subject! : null));
  readonly admin = computed(() => this.signedIn() && !!this.keycloak.tokenParsed?.['roles']?.includes('ADMIN'));
  readonly firstName = computed(() => (this.signedIn() ? (this.keycloak.tokenParsed?.['given_name'] as string) : ''));

  /** Retrouve une session ouverte sans quitter la page. Sans Keycloak, le catalogue reste consultable. */
  async restore(): Promise<void> {
    try {
      const ok = await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: location.origin + '/silent-check-sso.html',
        checkLoginIframe: false,
        messageReceiveTimeout: 5000,
      });
      this.signedIn.set(ok);
    } catch {
      this.unavailable.set(true);
      return;
    }
    if (this.signedIn()) {
      this.loadCustomer();
    }
  }

  async loadCustomer(): Promise<void> {
    try {
      this.customer.set(await firstValueFrom(this.http.post<Customer>('/api/customers', null)));
    } catch {
      this.customer.set(null); // le profil sera redemandé par la page qui en a besoin
    }
  }

  signIn(path = location.pathname): void {
    this.go(() => this.keycloak.login({ redirectUri: location.origin + path }));
  }

  register(): void {
    this.go(() => this.keycloak.register({ redirectUri: location.href }));
  }

  signOut(): void {
    this.go(() => this.keycloak.logout({ redirectUri: location.origin + '/' }));
  }

  async token(): Promise<string | undefined> {
    if (!this.signedIn()) {
      return undefined;
    }
    try {
      await this.keycloak.updateToken(30);
    } catch {
      this.signedIn.set(false);
    }
    return this.keycloak.token;
  }

  private go(action: () => Promise<void>): void {
    if (!this.unavailable()) {
      action().catch(() => this.unavailable.set(true));
    }
  }
}

export const withToken: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) {
    return next(request);
  }
  return from(inject(Session).token()).pipe(
    switchMap((t) => next(t ? request.clone({ setHeaders: { Authorization: `Bearer ${t}` } }) : request)),
  );
};

export const signedIn: CanActivateFn = (_, state) => {
  const session = inject(Session);
  if (!session.signedIn()) {
    session.signIn(state.url);
  }
  return session.signedIn();
};

export const adminOnly: CanActivateFn = () => inject(Session).admin();
