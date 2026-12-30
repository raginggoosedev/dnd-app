# syntax=docker/dockerfile:1.7
# Production image: the client is built, baked into the server jar, and served at "/".
#   docker build --target runtime -t dnd-app .
# Keep these in sync with mise.toml.
ARG JAVA_VERSION=27
ARG BUN_VERSION=1.5.0

# ---------- client-build: static bundle ----------
FROM oven/bun:${BUN_VERSION}-alpine AS client-build
WORKDIR /app/client
COPY client/package.json client/bun.lock ./
RUN bun install --frozen-lockfile
COPY client/ ./
# Empty = same origin (the server serves this bundle). Set to point the
# bundled client at a different server.
ARG VITE_API_URL=
ENV VITE_API_URL=${VITE_API_URL}
RUN bun run build

# ---------- build: server jar with the client inside ----------
FROM eclipse-temurin:${JAVA_VERSION}-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY buildSrc buildSrc
COPY server/build.gradle.kts server/
# Resolve dependencies in their own layer so source edits don't re-download them.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon -q :server:dependencies > /dev/null
COPY server server
# The API contract is packaged into the jar for Swagger UI at /docs.
COPY api api
COPY --from=client-build /app/client/dist client/dist
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon :server:bootJar

# ---------- runtime: slim JRE ----------
FROM eclipse-temurin:${JAVA_VERSION}-jre-alpine AS runtime
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /app/server/build/libs/server.jar app.jar
USER app
ENV PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=20s --retries=3 \
    CMD wget -qO- "http://127.0.0.1:${PORT}/health" > /dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
