# ============================================================
# User Service Dockerfile
# Multi-stage build: reduces final image size significantly
# ============================================================

# Stage 1: Build the application
# Uses Maven + JDK 17 to compile and package the jar
FROM maven:3.9.4-eclipse-temurin-17 AS builder
WORKDIR /build

# Copy parent POM first (allows Docker layer caching for dependencies)
COPY ../pom.xml /build/parent-pom.xml

# Copy service POM and source
COPY pom.xml .
COPY src ./src

# Build the jar, skip tests for faster Docker builds
# Tests should run in CI/CD, not during image creation
RUN mvn clean package -DskipTests \
    -pl . \
    -Dproject.parent.version=1.0.0

# Stage 2: Runtime image
# Uses smaller JRE-only image (no compiler/build tools)
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Create non-root user for security (never run as root in containers)
RUN addgroup -S banking && adduser -S banking -G banking
USER banking

# Copy the built jar from Stage 1
COPY --from=builder /build/target/*.jar app.jar

# Expose the service port
EXPOSE 8081

# JVM options for containers:
# -XX:+UseContainerSupport: respect Docker CPU/memory limits
# -XX:MaxRAMPercentage=75.0: use 75% of container RAM (leave some for OS)
ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-jar", "app.jar"]
