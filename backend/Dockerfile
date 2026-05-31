# Stage 1: Build the Maven application
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /app

# Copy pom.xml and source code
COPY pom.xml /app/
COPY src /app/src/

# Compile and package jar skipping tests for faster build
RUN mvn clean package -DskipTests

# Stage 2: Create execution environment
FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

# Copy executable jar from builder stage
COPY --from=builder /app/target/ipanalyzer-0.0.1-SNAPSHOT.jar /app/app.jar

# Expose web service port
EXPOSE 8080

# Run Spring Boot application
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
