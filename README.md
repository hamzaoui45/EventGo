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
- `Documentation/Postman/` : tests de sécurité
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

- Emails envoyés : http://localhost:8025
- Files de messages RabbitMQ : http://localhost:15672 (eventgo / eventgo_dev) ; la file `rest-events` montre chaque appel REST
- Tableau de bord Grafana du trafic RabbitMQ : http://localhost:3001 (eventgo / eventgo_dev)
- Annuaire des services : http://localhost:8761
- Administration de Keycloak : http://localhost:9080 (admin / admin)

Arrêter en gardant les données : `docker compose down`
Tout effacer et repartir de zéro : `docker compose down -v`
Voir ce que fait un service : `docker compose logs -f ticket-service`

Montrer l'expiration d'une réservation en une minute au lieu de quinze :
```powershell
$env:PAYMENT_TIMEOUT="1m"; docker compose up -d payment-service
```

## Tester la sécurité avec Postman
EventGo doit tourner. Dans Postman (application de bureau) : **Import**, choisir `Documentation/Postman/EventGo-Securite.postman_collection.json`, puis **Run** sur la collection.

Elle demande les tokens à Keycloak, puis vérifie les réponses : 401 sans token, 403 sans le bon rôle, 200 ou 202 avec le bon rôle. Le premier dossier crée dans Keycloak le client `eventgo-postman`, pour le développement seulement.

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
