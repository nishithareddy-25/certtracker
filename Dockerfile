# CertTracker — multi-stage Dockerfile for Render (free 512 MB tier)
# Build stage
FROM eclipse-temurin:21-jdk AS builder

WORKDIR /build

# Copy Maven wrapper and pom first for dependency layer caching
COPY mvnw .
COPY mvnw.cmd .
COPY .mvn .mvn
COPY pom.xml .

# Make wrapper executable and download dependencies
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline -DskipTests

# Copy source and package
COPY src ./src
RUN ./mvnw -B clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:21-jre AS runner

WORKDIR /app

# Create non-root user
RUN groupadd -r certtracker && useradd -r -g certtracker certtracker

# Copy the built JAR from builder
COPY --from=builder /build/target/certtracker-0.0.1-SNAPSHOT.jar app.jar

# Memory tuning for Render's 512 MB free tier
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -Dserver.port=${PORT:-8080}"

USER certtracker

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
