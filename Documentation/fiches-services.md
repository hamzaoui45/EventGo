# Fiches par microservice

## Fedi – event-service
Responsabilité : catalogue et cycle de vie des événements.  
Ne gère pas : billets, paiements, mails.

Base : PostgreSQL (H2 en local pour l’instant).  
Entités : Event, Category, EventStatus (DRAFT / PUBLISHED / CANCELLED / SOLD_OUT).

API :
- GET /api/events
- GET /api/events/{id}
- POST /api/events
- PUT /api/events/{id}
- PATCH /api/events/{id}/publish

Interactions :
- appelé par ticket-service (vérif capacité) — Feign
- appelé/appelle organizer-service — Feign
- si organizer down → pas de création d’événement

Port local : 8081

---

## Ramez – ticket-service
Responsabilité : réservations et billets.  
Ne gère pas : catalogue complet, paiement réel, envoi mail.

Base : PostgreSQL (H2 local).  
Entités : Reservation, Ticket, statuts PENDING / CONFIRMED / CANCELLED.

API :
- POST /api/reservations
- GET /api/reservations/{id}
- PATCH /api/reservations/{id}/confirm
- GET /api/tickets/{id}

Interactions :
- Feign vers event + customer + payment
- publie ReservationConfirmed sur RabbitMQ
- si event/customer down → refus réservation
- si payment down → reste PENDING

Port local : 8082

---

## Youssef – organizer-service
Responsabilité : profils organisateurs + lien avec leurs events.  
Ne stocke pas le détail complet des events (ça reste dans event-service).

Base : PostgreSQL (H2 local).  
Entités : Organizer, OrganizerStatus.

API :
- POST /api/organizers
- GET /api/organizers/{id}
- PUT /api/organizers/{id}
- GET /api/organizers/{id}/events
- GET /api/organizers/{id}/stats

Interactions :
- Feign vers event-service et ticket-service (stats)
- si event down → profil ok, mais pas de gestion d’événements

Port local : 8083

---

## Amine – payment-service
Responsabilité : paiements liés aux réservations (simulation ok).  
Ne stocke jamais les numéros de carte.

Base : PostgreSQL (H2 local).  
Entités : Payment, PaymentStatus (INITIATED / SUCCESS / FAILED).

API :
- POST /api/payments
- GET /api/payments/{id}
- PATCH /api/payments/{id}/confirm
- PATCH /api/payments/{id}/fail

Interactions :
- appelé par ticket-service (Feign)
- confirme le résultat au ticket-service
- publie PaymentSucceeded / PaymentFailed sur RabbitMQ
- si ticket down après succès → retry plus tard

Port local : 8084

---

## Arij – customer-service
Responsabilité : profils clients + accès à l’historique.  
Keycloak gère l’auth ; ici c’est le profil métier.

Base : MongoDB (désactivé au démarrage local pour l’instant).  
Entités : Customer, Preferences, status ACTIVE / BLOCKED.

API :
- POST /api/customers
- GET /api/customers/{id}
- PUT /api/customers/{id}
- GET /api/customers/{id}/reservations

Interactions :
- appelé par ticket-service avant réservation
- appelle ticket-service pour l’historique
- si ticket down → profil ok, historique indisponible

Port local : 8085

---

## Hamza – notification-service (MS5)
Responsabilité : envoyer les notifications sans bloquer le parcours.  
Techno avancée : RabbitMQ + worker d’envoi mail.

Base : MongoDB (désactivé au démarrage local pour l’instant).  
Entités : Notification, Template, DeliveryStatus.

Consomme RabbitMQ :
- PaymentSucceeded / PaymentFailed
- ReservationConfirmed
- éventuellement WelcomeCustomer / OrganizerApproved

API utile pour tests :
- GET /api/notifications
- POST /api/notifications/test
- POST /api/notifications/{id}/retry

Si le mail échoue : le paiement/billet reste valide, on retry l’envoi.

Port local : 8086
