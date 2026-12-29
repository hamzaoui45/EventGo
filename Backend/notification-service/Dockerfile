# docker build -t notification-service Backend/notification-service
# 1. Compilation avec Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY src src
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q package -Dmaven.test.skip=true

# 2. Image finale : seulement Java et le jar, sans Maven ni code source
FROM eclipse-temurin:17-jre-alpine
COPY --from=build /src/target/*-SNAPSHOT.jar /app.jar
USER nobody
EXPOSE 8086
ENTRYPOINT ["java", "-Xmx256m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-jar", "/app.jar"]
