# EventGo : ce qui est construit

## Vue d'ensemble

| Brique | Port sur l'ordinateur | Rôle |
|---|---|---|
| Site Angular | 4200 | catalogue, réservation, billets, espace organisateur, administration |
| api-gateway | 8080 | entrée unique, vérifie le token, trouve les services par Eureka |
| eureka-server | 8761 | annuaire des services |
| config-server | 8888 | réglages communs (`Backend/config-server/src/main/resources/config`) |
| Keycloak | 9080 | comptes et connexion |
| Six microservices | aucun | joignables seulement par la gateway |
| PostgreSQL | 5433 | une base et un compte par service (event, ticket, organizer, payment, Keycloak) |
| MongoDB | 27017 | une base pour customer, une pour notification |
| RabbitMQ | 5672, administration 15672 | événements asynchrones |
| Mailpit | 8025 | fausse boîte mail |
| Prometheus | aucun | collecte les mesures de RabbitMQ |
| Grafana | 3001 | tableau de bord du trafic RabbitMQ |

## Parcours de réservation

1. À la connexion, le site crée ou met à jour le profil : `POST /api/customers`.
2. `POST /api/reservations` : ticket-service vérifie le client, bloque les places chez event-service, crée la réservation `PENDING` et demande le paiement (OpenFeign).
3. Le client confirme le paiement simulé. payment-service publie le résultat sur RabbitMQ.
4. ticket-service lit ce résultat : il émet le billet et publie `ReservationConfirmed`, ou il annule et libère les places.
5. notification-service envoie les emails.

Sans paiement au bout de 15 minutes, payment-service publie `PaymentExpired` et les places sont libérées.

## Qui a le droit de quoi

| Personne | Droits |
|---|---|
| Visiteur | voir le catalogue et les profils publics des organisateurs |
| Client connecté | réserver, payer, voir ses propres billets |
| Organisateur validé | créer, publier et modifier ses propres événements, voir ses ventes |
| `ADMIN` | valider ou suspendre un organisateur, bloquer un client, renvoyer un email |
| `SERVICE` | compte technique de ticket-service et organizer-service : bloquer des places, créer un paiement, lire les ventes |

Chaque service vérifie lui-même le token et les droits, en plus de la gateway.
« Organisateur » n'est pas un rôle Keycloak : event-service demande à organizer-service si le profil est validé.

## Contrat RabbitMQ

| Exchange (fanout) | Types | Publié par | Lu par |
|---|---|---|---|
| `payment-events` | `PaymentSucceeded`, `PaymentFailed`, `PaymentExpired` | payment-service | ticket-service, notification-service |
| `reservation-events` | `ReservationConfirmed` | ticket-service | notification-service |
| `customer-events` | `WelcomeCustomer` | customer-service | notification-service |
| `organizer-events` | `OrganizerApproved` | organizer-service | notification-service |

Chaque appel REST des six services (`/api/**`) envoie aussi un message dans la file `rest-events` : service, méthode, adresse, statut et durée.
Aucun service ne la lit : elle sert à voir le trafic dans RabbitMQ. Elle garde les 1000 derniers appels, pendant un jour. RabbitMQ arrêté ne bloque pas l'API.

Chaque lecteur a sa propre file, `<service>.<exchange>` : par exemple `ticket-service.payment-events`.
Le service qui publie déclare aussi ces files : aucun événement n'est perdu si un lecteur n'a encore jamais démarré.

```json
{
  "eventId": "ReservationConfirmed-<id réservation>",
  "type": "ReservationConfirmed",
  "occurredAt": "2026-12-29T10:00:00Z",
  "correlationId": "<id réservation>",
  "recipient": { "customerId": "...", "name": "Lina Trabelsi", "email": "lina@example.com" },
  "data": { "reservationId": "...", "eventTitle": "...", "eventDate": "...", "location": "...", "quantity": 2, "ticketCode": "EVG-..." }
}
```

`eventId` reste identique si le même événement est renvoyé : c'est ce qui évite les doubles emails.
Un message que notification-service ne peut pas lire est mis de côté dans `<exchange>-dlq`.

## En cas de panne

| Panne | Effet |
|---|---|
| event-service ou customer-service | réservation refusée (503) |
| organizer-service | pas de création ni de publication d'événement |
| payment-service | réservation `PENDING`, paiement redemandé toutes les 10 s |
| ticket-service | profil client disponible, historique et ventes indisponibles |
| RabbitMQ | paiement non enregistré (503), à renvoyer |
| serveur mail | 5 essais espacés, puis « Renvoyer » dans l'administration |
| Keycloak | catalogue visible, connexion impossible |

## Écarts avec le dossier de conception

- La réservation est confirmée par RabbitMQ, comme dans les slides (étapes 5 à 8). `PATCH /api/reservations/{id}/confirm` n'existe pas : il permettrait d'obtenir un billet sans payer.
- event-service a `PUT` et `DELETE /api/events/{id}/holds/{reservationId}` pour bloquer et libérer les places, et `GET /api/events/mine`.
- `POST /api/customers` lit le nom et l'email dans le token, pas dans la requête.
- PostgreSQL remplace H2 dès le développement.
- Hors périmètre dans le dossier, donc pas fait : remboursement, plan de salle, revente. L'annulation d'un événement par son organisateur n'est pas faite non plus.

## Avant une vraie mise en ligne

Tout ici est réglé pour le développement : mots de passe dans les fichiers, HTTP sans chiffrement, Keycloak en mode `start-dev`, adresse `localhost` écrite dans le site (`Frontend/src/app/core/session.ts`), tables créées par Hibernate (`ddl-auto: update`), emails non vérifiés à l'inscription, paiement simulé.
