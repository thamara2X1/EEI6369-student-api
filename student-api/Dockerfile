# syntax=docker/dockerfile:1

############################
# Stage 1 - build (JDK + Maven, discarded after build)
############################
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Copy pom first so the dependency layer is cached between builds
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Tests already run in the CI "Build & Test" stage
RUN mvn -B -q package -DskipTests

############################
# Stage 2 - runtime (minimal JRE only, no build tools, no source code)
############################
FROM eclipse-temurin:17-jre-alpine

# Unprivileged, non-root user for the application
RUN addgroup -S spring && adduser -S -G spring -H -s /sbin/nologin spring

WORKDIR /app
COPY --from=build --chown=spring:spring /workspace/target/student-api.jar app.jar

USER spring:spring
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
