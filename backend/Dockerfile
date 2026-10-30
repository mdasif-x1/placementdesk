# Multi-stage Dockerfile for PlacementDesk Spring Boot Backend
# Build stage
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Cache dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Build application artifact
COPY src ./src
RUN mvn clean package -DskipTests -B

# Runtime stage
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# Run as non-root user for security
RUN addgroup --system spring && adduser --system --ingroup spring spring
USER spring:spring

# Copy built JAR from build stage
COPY --from=build --chown=spring:spring /workspace/target/placementdesk-backend-0.0.1-SNAPSHOT.jar app.jar

ENV PORT=8081
ENV SPRING_PROFILES_ACTIVE=prod

EXPOSE 8081

# Launch Spring Boot with dynamic port binding for Render/hosted environments
ENTRYPOINT ["sh", "-c", "java -Djava.security.egd=file:/dev/./urandom -Dserver.port=${PORT} -jar app.jar"]

