# EventGo – Dossier de conception (Validation 1)

## 1. Sujet
EventGo est une plateforme pour trouver des événements, réserver une place, payer et recevoir son billet.  
L’idée c’est de centraliser ce qui est souvent éparpillé (pages orga, réseaux sociaux, paiements à part).

## 2. Acteurs
- Client : cherche un événement, réserve, paie, voit ses billets
- Organisateur : crée/publie ses événements et suit les ventes
- Admin : contrôle les comptes / contenus si besoin

Parcours principal :  
recherche → réservation → paiement → confirmation + billet (email)

## 3. Périmètre
On garde pour le mini-projet :
- catalogue d’événements
- organisateurs / clients
- réservations + billets
- paiement (simulé ok)
- notifications async

On laisse de côté pour l’instant :
- plan de salle détaillé
- remboursements complexes
- app mobile
- revente de billets

## 4. Découpage microservices
| Service | Responsable | Rôle |
|---|---|---|
| event-service | Fedi | catalogue événements |
| ticket-service | Ramez | réservations / billets |
| organizer-service | Youssef | profils organisateurs |
| payment-service | Amine | paiements |
| customer-service | Arij | profils clients |
| notification-service | Hamza | emails / RabbitMQ (MS5) |

Chaque service a sa responsabilité métier. On ne découpe pas “par table”.

## 5. Données (1 base par service)
| Service | Base | Pourquoi |
|---|---|---|
| event-service | PostgreSQL | données structurées + capacité |
| ticket-service | PostgreSQL | réservations transactionnelles |
| organizer-service | PostgreSQL | profils stables |
| payment-service | PostgreSQL | historique paiement fiable |
| customer-service | MongoDB | profils plus souples |
| notification-service | MongoDB | logs de mails / payloads variables |

Important : aucune base partagée. Les services s’échangent des ids, pas leurs tables.

Pour démarrer facilement en local (Validation 1), les services SQL tournent avec H2.  
La cible reste PostgreSQL / MongoDB comme ci-dessus.

## 6. Interactions
Sync (OpenFeign) quand on a besoin d’une réponse tout de suite :
- ticket → event (dispo)
- ticket → customer (client existe ?)
- ticket → payment (payer)
- payment → ticket (confirmer / échouer)
- organizer ↔ event
- customer → ticket (historique)

Async (RabbitMQ) pour ne pas bloquer le parcours :
- après paiement / confirmation → notification-service envoie l’email

Si un service est down :
- event down → pas de nouvelle réservation
- payment down → réservation reste PENDING
- notification down → le métier continue, le mail sera renvoyé plus tard

## 7. Architecture technique
Stack :
Frontend Angular, API Gateway, Eureka, Config Server, Keycloak, 6 MS Spring Boot, RabbitMQ, Docker.

Diagramme : `Documentation/Diagrams/architecture-eventgo.png`

## 8. API prévues (résumé)
- event : GET/POST/PUT `/api/events`
- ticket : POST `/api/reservations`, GET `/api/tickets/{id}`
- organizer : POST/GET/PUT `/api/organizers`
- payment : POST `/api/payments`
- customer : POST/GET/PUT `/api/customers`
- notification : consultation / retry + consommation RabbitMQ

Détails par service dans les fiches ci-dessous.

## 9. Organisation
- 1 étudiant = 1 microservice
- slides : `Documentation/Presentation/`
- code : `Backend/`
- frontend Angular après validation de la conception
