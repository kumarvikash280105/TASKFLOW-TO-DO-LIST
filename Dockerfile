# Multi-stage Dockerfile for TaskFlow (Spring Boot 3 + Java 21)

FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir -p /app/uploads /app/logs
COPY --from=builder /build/target/taskflow-1.0.0.jar /app/app.jar

EXPOSE 8080
ENV SERVER_PORT=8080 \
    TASKFLOW_UPLOAD_DIR=/app/uploads \
    LOG_PATH=/app/logs

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
