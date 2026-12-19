# syntax=docker/dockerfile:1
# HeritageQuest — Progress Service
# Build: docker build -t heritage-progress-service .
# Run:   docker compose up --build   (xem docker-compose.yml)
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/progress-service-*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
