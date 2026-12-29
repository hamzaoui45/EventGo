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
- `Frontend/` : Angular (après validation de la conception)
- `Documentation/Presentation/` : slides de la validation
- `Documentation/Diagrams/` : diagramme d’architecture

## Lancer un service
```powershell
cd Backend\event-service
.\mvnw.cmd spring-boot:run
```
Health check : http://localhost:8081/api/health

Ports : event 8081 | ticket 8082 | organizer 8083 | payment 8084 | customer 8085 | notification 8086
