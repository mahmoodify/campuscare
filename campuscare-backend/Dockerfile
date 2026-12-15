# CampusCare backend image: builds the application with Maven, then runs it on a small Java 17 runtime.
#
#   docker build -t campuscare-backend .
#   docker compose --profile app up -d --build      (the normal way, with PostgreSQL, see docs/DOCKER.md)
#
# Needs Docker 23 or newer (BuildKit is on by default; it caches the Maven downloads between builds).

# ---------- stage 1: build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
# The pom first, so the downloaded libraries are cached until the pom changes.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
# The tests are not run here (they run in CI and with "mvn test"); this keeps the image build fast and without a database.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -Dmaven.test.skip=true package \
 && cp target/campuscare-backend-*.jar /build/app.jar

# ---------- stage 2: run ----------
FROM eclipse-temurin:17-jre-alpine
# Not root: the application gets its own user and one writable folder for the log files.
RUN addgroup -S campuscare && adduser -S -G campuscare campuscare \
 && mkdir -p /app/logs && chown campuscare:campuscare /app/logs
WORKDIR /app
COPY --from=build --chown=campuscare:campuscare /build/app.jar /app/app.jar
USER campuscare

ENV SERVER_PORT=8080 \
    LOG_DIR=/app/logs \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
VOLUME /app/logs

# "healthy" = GET /actuator/health answers 200 (UP, or DEGRADED = works without AI). The wget of the alpine image is enough.
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -q -O /dev/null "http://127.0.0.1:${SERVER_PORT}/actuator/health" || exit 1

# "exec" makes Java the main process, so "docker stop" reaches it and the application shuts down cleanly.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
