# Construcción reproducible del servicio Spring Boot con Java 21.
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY ventas-service/pom.xml ventas-service/pom.xml
COPY ventas-service/src ventas-service/src
RUN mvn -B -f ventas-service/pom.xml clean package -DskipTests

# Imagen de ejecución reducida; curl se usa únicamente en el healthcheck.
FROM eclipse-temurin:21-jre-jammy
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/ventas-service/target/ventas-service-0.1.0-SNAPSHOT.jar /app/ventas-service.jar
EXPOSE 8083
HEALTHCHECK --interval=20s --timeout=5s --start-period=40s --retries=5 \
    CMD curl -fsS http://localhost:8083/actuator/health | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/ventas-service.jar"]
