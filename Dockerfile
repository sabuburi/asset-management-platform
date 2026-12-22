# syntax=docker/dockerfile:1

# ---- Build stage ----
FROM maven:3.10-eclipse-temurin-25 AS build
WORKDIR /workspace

# Cache dependencies in a separate layer until pom.xml changes.
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
RUN mvn -B -ntp -DskipTests package

# ---- Runtime stage ----
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S -g 1001 ams && adduser -S -u 1001 -G ams ams
WORKDIR /app

COPY --from=build /workspace/target/ams.jar /app/app.jar
RUN chown -R ams:ams /app

USER 1001:1001
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
	CMD ["wget", "-q", "-O", "/dev/null", "http://localhost:8080/api/health"]

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
