# ─── Build stage ──────────────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /app

# Copy pom.xml first for dependency caching layer
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src

RUN mvn package -DskipTests -B && \
    mv target/vms-1.0.0-SNAPSHOT.jar app.jar

# ─── Runtime stage ─────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine

RUN apk add --no-cache curl ffmpeg

WORKDIR /app

# JFR dump directory
RUN mkdir -p /var/log/vms && chmod 755 /var/log/vms

COPY --from=builder /app/app.jar ./app.jar

EXPOSE 8080

# Spring Boot resolves ${ENV_VAR:default} from environment variables at startup.
# Key env vars set by docker-compose.yml:
#   SPRING_PROFILES_ACTIVE=prod
#   SPRING_DATASOURCE_URL=jdbc:mariadb://db:3306/vms_pro
#   SPRING_DATASOURCE_USERNAME=root
#   SPRING_DATASOURCE_PASSWORD=vmspass
#   SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:29092
#   VMS_STREAM_GATEWAY_URL=rtsp://videos:8554
#   VMS_STREAM_GATEWAY_API=http://videos:9997
#   VMS_SFU_NODES_0=http://localhost:8889
ENTRYPOINT ["java", "-jar", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "app.jar"]