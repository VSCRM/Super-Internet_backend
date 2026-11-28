# syntax=docker/dockerfile:1

# ---- Stage 1: build the jar (Maven + JDK 25) ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# Wrapper and pom first: this layer (all dependencies) stays cached until pom.xml changes.
# sed removes Windows line endings, which break the #!/bin/sh line of mvnw
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
# Tests need Docker (Testcontainers), so they run locally or in CI, not while the image is built
RUN ./mvnw -B -q -Dmaven.test.skip=true package

# ---- Stage 2: run the jar (JRE only, no root) ----
FROM eclipse-temurin:25-jre
LABEL org.opencontainers.image.source="https://github.com/VSCRM/Super-Internet_backend"
WORKDIR /app

RUN useradd --system --uid 10001 appuser
COPY --from=build /app/target/*.jar app.jar
USER appuser

# Docker Compose support is for local development only: inside the container the database comes from SPRING_DATASOURCE_*.
# native: trust X-Forwarded-* of the platform proxy, so Google login builds https redirect addresses.
# MaxRAMPercentage + SerialGC: the JVM must fit into a small (512 MB) free instance
ENV SPRING_DOCKER_COMPOSE_ENABLED=false \
    SERVER_FORWARD_HEADERS_STRATEGY=native \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC"

# The real port comes from the PORT variable (see server.port); Render sets it itself
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
