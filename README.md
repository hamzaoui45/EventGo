# EventGo

Projet AWD – plateforme de billetterie d’événements.

## Groupe
- Fedi — event-service
- Ramez — ticket-service
- Youssef — organizer-service
- Amine — payment-service
- Arij — customer-service
- Hamza — notification-service

## Contenu du dépôt
- `Backend/` : les 6 microservices Spring Boot
- `Backend/` contient aussi `api-gateway`, `eureka-server` et `config-server`
- `Frontend/` : le site Angular
- `Infra/` : comptes Keycloak et bases PostgreSQL
- `Documentation/Presentation/` : slides de la validation
- `Documentation/Diagrams/` : diagramme d’architecture

## Lancer EventGo
Il faut seulement Docker Desktop, avec au moins 6 Go de mémoire. À la racine du projet :
```powershell
docker compose up -d --build
```
Le premier lancement télécharge tout et prend plusieurs minutes. Ensuite, le site est sur http://localhost:4200

| Compte | Mot de passe | Pour essayer |
|---|---|---|
| lina | lina | réserver, payer, voir son billet |
| sami | sami | créer et publier un événement, voir les ventes |
| admin | admin | valider un organisateur, bloquer un client, suivre les emails |

- RabbitMQ : http://localhost:15672 (développement local : `eventgo` / `eventgo_dev`). Exchange direct `eventgo.events`. Les ports AMQP 5672 et web 15672 sont publiés uniquement sur la boucle locale.
- Emails envoyés : http://localhost:8025
- Annuaire des services : http://localhost:8761
- Administration de Keycloak : http://localhost:9080 (admin / admin)

Arrêter en gardant les données : `docker compose down`
Tout effacer et repartir de zéro : `docker compose down -v`
Voir ce que fait un service : `docker compose logs -f ticket-service`

Montrer l'expiration d'une réservation en une minute au lieu de quinze :
```powershell
$env:PAYMENT_TIMEOUT="1m"; docker compose up -d payment-service
```

## Messagerie

Les services utilisent Spring AMQP avec RabbitMQ. Les messages de paiement sont distribués à deux files distinctes pour les billets et les notifications. Voir [les routes et contrôles](Documentation/architecture-realisee.md). Pour personnaliser les identifiants au premier lancement, définir RABBITMQ_USER et RABBITMQ_PASSWORD avant la création du volume. Les anciens supports PDF et PNG décrivent l’architecture initiale.

## Travailler sur le code
Après une modification : `docker compose up -d --build event-service`

Sans Docker pour les services (Java 17 et Node 22.22 ou plus) :
```powershell
docker compose up -d postgres mongodb rabbitmq keycloak mailpit
```
puis, un terminal par service, dans cet ordre : `config-server`, `eureka-server`, les six services, `api-gateway`
```powershell
cd Backend\config-server; .\mvnw.cmd spring-boot:run
```
Ajoutez `$env:EVENTGO_DEMO_DATA="true"` avant de lancer organizer-service et event-service pour avoir les événements de démonstration.

et pour le site : `cd Frontend; npm ci; npm start`

Tests : `.\mvnw.cmd test` dans un service (Docker doit tourner), `npm test` dans `Frontend`

Détails : `Documentation/architecture-realisee.md`
