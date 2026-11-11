# ==============================================================================
# Multi-stage Dockerfile for SocialOrbit Spring Boot Backend
# Optimized for production deployment on Render (Java 21)
# ==============================================================================

# ------------------------------------------------------------------------------
# Stage 1: Build stage
# ------------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Copy pom.xml first to leverage Docker layer caching for dependencies
COPY backend/pom.xml .

# Download dependencies offline to cache dependencies layer
RUN mvn dependency:go-offline -B || true

# Copy backend source tree
COPY backend/src ./src

# Build production executable fat JAR, skipping tests
RUN mvn clean package -DskipTests -B

# ------------------------------------------------------------------------------
# Stage 2: Production Runtime stage
# ------------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

# Create a dedicated non-root user and group for runtime security
RUN groupadd -r socialorbit && useradd -r -g socialorbit -d /app -s /sbin/nologin socialorbit

RUN mkdir -p /app/.socialorbit/uploads && chown -R socialorbit:socialorbit /app

# Copy packaged jar from the build stage
COPY --from=build --chown=socialorbit:socialorbit /app/target/*.jar app.jar

# Render dynamically injects the PORT environment variable at runtime
ENV PORT=8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC"

# Expose default port for documentation and container metadata
EXPOSE 8080

# Switch to non-root user
USER socialorbit

# Launch the Spring Boot application binding to Render's $PORT
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -Dserver.port=${PORT:-8080} -jar app.jar"]
