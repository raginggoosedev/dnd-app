# dnd-app

A Kotlin/Spring Boot server and a React single-page client, built and shipped
as one stack by default: the server serves the client at `/` and the API from
the same origin. Each side can also be hosted on its own, and the client can be
pointed at any running server.

## Repo overview

```
api/openapi.yaml             the API contract (OpenAPI 3.0.3), the only hand-edited API definition
server/                      Spring Boot app (Kotlin, package dnd.server)
  build.gradle.kts           packages client/dist into the jar under /static
  src/main/kotlin/dnd/server/
    DndApplication.kt        entry point
    HealthController.kt      GET /health -> {"status":"ok","time":"..."}
    WebConfig.kt             serves the client (SPA fallback) and CORS
    health/api/              generated from api/openapi.yaml (interfaces + DTOs); never edit
    users/                   User entity and UserRepository (Spring Data JPA)
  src/main/resources/
    application.yml
    db/migration/            Flyway SQL migrations (V1__create_users.sql, ...)
  src/test/                  integration tests (stand-in client bundle, Postgres via Testcontainers)
  .env.example               server config: PORT, POSTGRES_*, DB_HOST/DB_PORT, CORS_ALLOWED_ORIGINS
client/                      Vite + React + TypeScript + Tailwind CSS, managed with bun
  src/App.tsx                status page that polls /health
  src/api.ts                 API base URL (VITE_API_URL) and fetch helpers
  src/*.test.ts(x)           Vitest + Testing Library tests (jsdom); setup in src/test/
  .env.example               client config: VITE_API_URL
mise.toml                    pinned tool versions (Java, bun) and project tasks
build.gradle.kts, settings.gradle.kts, gradlew   Gradle build (wrapper pins Gradle)
buildSrc/                    Gradle build logic: the API code generator task (pins the generator version)
Dockerfile                   client-build (bun) -> build (Gradle) -> runtime (JRE)
docker-compose.yml.example   app + PostgreSQL; copy to docker-compose.yml (gitignored)
```

Stack: Java 27 (Temurin), Kotlin 2.5, Spring Boot 4.2 (Spring Data JPA, Flyway), PostgreSQL 18, Gradle 9.9, bun 1.5, React 19, Vite 8, Vitest 5, TypeScript 7, Tailwind CSS 4.

### How a request is routed

1. Controllers come first, so `/health` (and any future endpoint) is always handled by the server.
2. Otherwise the path is looked up in the client bundle (`classpath:/static`, i.e. `client/dist`).
   Real files such as `/assets/index-abc123.js` are served as-is.
3. Paths without a file extension that aren't files (`/`, `/campaigns/42`) get `index.html`, so the
   client router can handle them. Missing files with an extension (`/nope.js`) return 404.

A jar built without `client/dist` is API-only, and every non-API path returns 404.

## Using mise

[mise](https://mise.jdx.dev) installs the exact tool versions this repo pins
(`[tools]` in `mise.toml`) and runs the project's tasks (`[tasks]`). You don't
need Java or bun installed globally. The Gradle version comes from the wrapper.

### Install

Pick one:

```sh
curl https://mise.run | sh     # any Linux/macOS; installs to ~/.local/bin/mise
brew install mise              # macOS / Linuxbrew
sudo pacman -S mise            # Arch
winget install jdx.mise        # Windows
```

Other options are listed at https://mise.jdx.dev/installing-mise.html.

### Activate it in your shell

Activation puts the pinned tools on your `PATH` whenever you are inside the repo.
Add one line to your shell config, then open a new shell:

```sh
echo 'eval "$(mise activate bash)"' >> ~/.bashrc                 # bash
echo 'eval "$(mise activate zsh)"' >> ~/.zshrc                   # zsh
echo 'mise activate fish | source' >> ~/.config/fish/config.fish # fish
```

If you'd rather not activate it, prefix commands with `mise exec --`
(e.g. `mise exec -- java -version`). `mise run <task>` works either way.

### First-time setup in this repo

```sh
mise trust      # allow this repo's mise.toml (mise asks once per config file)
mise install    # download the pinned Java and bun
mise tasks      # list the available tasks
```

### Tasks

| Task | What it does |
|---|---|
| `mise run dev` | Run the server and client together with hot reload (Ctrl-C stops both). See [Development](#development) |
| `mise run dev:server` | Server only, on :8080, restarting on Kotlin/resource changes |
| `mise run dev:client` | Client only, Vite on :5173, with hot module reload |
| `mise run build` | Build the client, then the server jar with the client inside (`server/build/libs/server.jar`) |
| `mise run build:client` | Build only the client into `client/dist` |
| `mise run build:server` | Build only the jar (bundles `client/dist` if present, otherwise API-only) |
| `mise run start` | Run the built jar from `server/`, reading `server/.env` |
| `mise run test` | Server and client tests, run in parallel |
| `mise run test:server` | Server integration tests (JUnit, `server/src/test`) |
| `mise run test:client` | Client type check, then Vitest tests (`client/src/**/*.test.ts(x)`) |
| `mise run generate:server` | Generate server interfaces and DTOs from `api/openapi.yaml`. See [API contract](#api-contract) |
| `mise run check:generated` | Fail if generated API code is stale or edited, or an `api/` folder holds hand-written files |
| `mise run clean` | Delete server and client build output |
| `mise run clean:server` | Delete `server/build` |
| `mise run clean:client` | Delete `client/dist` |
| `mise run docker:build` | Build the production image `dnd-app` (see [Troubleshooting](#troubleshooting-build-cant-reach-the-network) if it can't reach the network) |
| `mise run docker:up` | Build and start the stack with docker compose (needs `docker-compose.yml`, copied from the example) |

### Development

```sh
mise run dev                   # open http://localhost:5173
```

- **Client:** Vite serves it on :5173 and updates the browser on save.
- **Server:** runs on :8080. A background Gradle build recompiles on save, and
  spring-boot-devtools restarts the app (about 2s).
- **How they connect:** the client calls the server directly. The dev tasks set
  `VITE_API_URL=http://localhost:8080` for the client and
  `CORS_ALLOWED_ORIGINS=http://localhost:5173` for the server. This is the same
  mechanism used when the two are hosted separately, so there's no proxy and no
  route list to maintain.
- **Use :5173, not :8080.** The server on :8080 serves whatever was last built
  into `client/dist`, which may be out of date.
- **Ports are fixed** (`strictPort`). If 5173 is taken, Vite exits instead of
  moving to another port, which would break the CORS origin.

### Updating tool versions

Change the version in `mise.toml` and run `mise install`. The Dockerfile pins
the same versions in `JAVA_VERSION` and `BUN_VERSION`, so update those too.
For Gradle, run `./gradlew wrapper --gradle-version <x.y.z>`.

## API contract

`api/openapi.yaml` is the single, hand-edited definition of the API. Server
code is generated from it and committed:

```
server/src/main/kotlin/dnd/server/
  health/
    HealthController.kt     hand-written: implements HealthApi
    api/                    generated: HealthApi.kt (interface), HealthResponse.kt (DTO)
  common/api/               generated: schemas used by more than one feature
```

- **Features come from tags.** Each operation has exactly one tag, and the tag decides its
  package: `Health` -> `dnd.server.health.api`. A schema used only by one feature's operations is
  generated into that feature's `api/`. A schema used by several features goes to `common/api/`.
- **`api/` folders are generated.** Every generated file starts with
  `// Generated from api/openapi.yaml by mise run generate:server. Do not edit.` Regenerating
  overwrites those files and deletes the ones the spec no longer produces (removed operations,
  renamed schemas). Files without that header are never touched, but don't put hand-written code
  in `api/`: `check:generated` fails on it. Controllers live in the feature folder itself. If you
  copy generated code into a hand-written file, remove the header.
- **Generator settings** are in `server/build.gradle.kts` (`generateServerApi`). The generator
  version is pinned in `buildSrc/build.gradle.kts`.

Workflow:

1. Edit `api/openapi.yaml`.
2. `mise run generate:server`
3. Implement or update the controller until it compiles.
4. Commit the spec, the generated files and the implementation together.

`mise run check:generated` regenerates and fails if anything in an `api/` folder
changed (you forgot step 2, or a generated file was edited by hand), or if an
`api/` folder contains a file without the header.

## Configuration

Each side has its own `.env.example`. Copy it to `.env` (gitignored) and edit:

```sh
cp server/.env.example server/.env
cp client/.env.example client/.env
```

| File | Variable | Default | Meaning |
|---|---|---|---|
| `server/.env` | `PORT` | `8080` | Port the server listens on |
| `server/.env` | `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | `dnd` / `dnd` / `dnd` | Database name and credentials. The server connects with them, and compose's `db` service is created with them |
| `server/.env` | `DB_HOST` / `DB_PORT` | `localhost` / `5432` | Where the server finds PostgreSQL (compose overrides `DB_HOST` to `db`) |
| `server/.env` | `CORS_ALLOWED_ORIGINS` | empty | Comma-separated browser origins allowed to call the API |
| `client/.env` | `VITE_API_URL` | empty | Base URL of the server. Empty means same origin |

Real environment variables override `.env` values on the server. `VITE_API_URL`
is baked into the client at **build time**, so rebuild the client after changing it.

## Database

The server needs PostgreSQL. `docker-compose.yml.example` includes one (`db`,
Postgres 18, data in the `db-data` volume), published on host port 5432. It
reads its database name and credentials from `server/.env`, the same values the
server connects with, so `server/.env` must exist before `docker compose up`.
Postgres only applies them when it first creates the volume. To change them
later, use `ALTER USER` in psql, or reset with `docker compose down -v`.

- **Schema:** owned by [Flyway](https://documentation.red-gate.com/flyway). Migrations in
  `server/src/main/resources/db/migration` run automatically when the server starts. To change the
  schema, add a new file (`V2__add_something.sql`, ...). Never edit a migration that has already
  been applied anywhere.
- **Entities:** Hibernate doesn't create tables (`ddl-auto: validate`). It only checks at startup
  that the entities in `dnd.server` match the migrated schema, and refuses to start if they don't.
- **Tests:** `./gradlew :server:test` starts a throwaway Postgres container with
  Testcontainers, so Docker must be running. No local database needed.
- **psql:** `docker compose exec db psql -U dnd -d dnd`
- **Reset (deletes all data):** `docker compose down -v`

## Running it

### One stack (default)

With mise (start just the database from compose first):

```sh
cp docker-compose.yml.example docker-compose.yml
docker compose up -d db
mise run build
mise run start                 # http://localhost:8080
```

With Docker (app and database):

```sh
cp docker-compose.yml.example docker-compose.yml
docker compose up --build      # http://localhost:8080
```

Opening `/` shows the status page. `/health` returns JSON.

### Hosting the client and server separately

1. **Server:** build it with `mise run build:server` (API-only if `client/dist` is absent),
   or use the Docker image. Point `DB_HOST`/`DB_PORT` and the `POSTGRES_*` variables at your PostgreSQL, and set
   `CORS_ALLOWED_ORIGINS` to the client's origin, e.g. `CORS_ALLOWED_ORIGINS=https://app.example.com`.
2. **Client:** set `VITE_API_URL=https://api.example.com` in `client/.env`, run
   `mise run build:client`, and upload `client/dist/` to any static host. Configure the host to
   serve `index.html` for unknown paths so client routes work.

To point a local client build at a remote server, set `VITE_API_URL` and
rebuild. `bun run preview` (in `client/`) serves the build on http://localhost:4173.

## Production image

```sh
docker build --target runtime -t dnd-app .
docker run -p 8080:8080 --env-file server/.env dnd-app
```

The container needs a reachable PostgreSQL. Inside Docker, `localhost` is the container itself, so
set `DB_HOST` to the database's real host.

The image runs as a non-root user. Its healthcheck calls `/health`. Pass
`--build-arg VITE_API_URL=...` to bake a different server URL into the bundled client.

### Troubleshooting: build can't reach the network

If the Docker build fails with `UnknownHostException` (Gradle) or `bun install`
hangs, BuildKit's build network can't reach the internet on your host. Build on
the host network instead: `docker build --network=host ...`, or uncomment
`network: host` under `build:` in `docker-compose.yml`.
