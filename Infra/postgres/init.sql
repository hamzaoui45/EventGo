-- Un compte et une base par service : aucun ne peut lire les tables d'un autre.
CREATE USER event_user WITH PASSWORD 'event_dev';
CREATE DATABASE event_db OWNER event_user;
REVOKE CONNECT ON DATABASE event_db FROM PUBLIC;

CREATE USER ticket_user WITH PASSWORD 'ticket_dev';
CREATE DATABASE ticket_db OWNER ticket_user;
REVOKE CONNECT ON DATABASE ticket_db FROM PUBLIC;

CREATE USER organizer_user WITH PASSWORD 'organizer_dev';
CREATE DATABASE organizer_db OWNER organizer_user;
REVOKE CONNECT ON DATABASE organizer_db FROM PUBLIC;

CREATE USER payment_user WITH PASSWORD 'payment_dev';
CREATE DATABASE payment_db OWNER payment_user;
REVOKE CONNECT ON DATABASE payment_db FROM PUBLIC;

CREATE USER keycloak_user WITH PASSWORD 'keycloak_dev';
CREATE DATABASE keycloak_db OWNER keycloak_user;
REVOKE CONNECT ON DATABASE keycloak_db FROM PUBLIC;
