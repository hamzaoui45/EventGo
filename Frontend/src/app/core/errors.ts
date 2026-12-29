import { HttpErrorResponse } from '@angular/common/http';

/** Les services écrivent leurs erreurs dans "detail" (RFC 9457). */
export function messageOf(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Connexion au serveur impossible. Vérifiez votre réseau, puis réessayez.';
    }
    if (error.status === 401) {
      return 'Votre session a expiré. Connectez-vous à nouveau.';
    }
    const detail = error.error?.detail;
    if (typeof detail === 'string' && error.status !== 400) {
      return detail;
    }
    if (error.status === 400) {
      return 'Certains champs sont incorrects. Corrigez-les, puis réessayez.';
    }
  }
  return "L'opération n'a pas abouti. Réessayez dans un instant.";
}
