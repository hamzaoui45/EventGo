# Le même fichier construit tous les services sauf notification-service, qui a le sien : docker build --build-arg SERVICE=event-service Backend
FROM maven:3.9-eclipse-temurin-17 AS build
ARG SERVICE
WORKDIR /src
COPY ${SERVICE}/pom.xml .
COPY ${SERVICE}/src src
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q package -Dmaven.test.skip=true

FROM eclipse-temurin:17-jre-alpine
COPY --from=build /src/target/*-SNAPSHOT.jar /app.jar
USER nobody
# Neuf JVM sur un ordinateur portable : mémoire limitée, démarrage rapide
ENTRYPOINT ["java", "-Xmx256m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-jar", "/app.jar"]
