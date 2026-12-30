# dnd-app

A Kotlin/Spring Boot server and a React single-page client, built and shipped
as one stack by default: the server serves the client at `/` and the API from
the same origin. Each side can also be hosted on its own, and the client can be
pointed at any running server.

## Repo overview

```
api/openapi.yaml             the API contract (OpenAPI 3.0.3): the single source of truth for the API
docs/endpoints.md            how to add, change and remove endpoints
docs/checks.md               linting, formatting, checks and CI
.github/workflows/           CI: build and test, lint and format, API contract, migration check
server/                      Spring Boot app (Kotlin, package dnd.server)
  build.gradle.kts           server build, API generator settings, packages client/dist into the jar
  src/main/kotlin/dnd/server/
    DndApplication.kt        entry point
    WebConfig.kt             serves the client (SPA fallback) and CORS
    docs/DocsConfig.kt       Swagger UI at /docs (only when DEBUG=true)
    health/
      HealthController.kt    implements HealthApi: GET /health
      api/                   generated from api/openapi.yaml (HealthApi, HealthResponse); never edit
    users/                   User entity and UserRepository (Spring Data JPA)
  src/main/resources/
    application.yml
    db/migration/            Flyway SQL migrations (V1__create_users.sql, ...)
    docs/index.html          the Swagger UI page (the spec is copied in from api/openapi.yaml at build time)
  src/test/                  integration tests incl. ApiContractTest and the /docs tests (Postgres via Testcontainers)
  .env.example               server config: PORT, DEBUG, POSTGRES_*, DB_HOST/DB_PORT, CORS_ALLOWED_ORIGINS
client/                      Vite + React + TypeScript + Tailwind CSS, managed with bun
  openapi-ts.config.ts       API client generator settings
  eslint.config.js           lint rules, incl. "API calls only through the generated fetchers"
  src/App.tsx                status page that polls /health
  src/api/                   generated from api/openapi.yaml (fetchers, types, Zod schemas); never edit
  src/api-client.ts          runtime settings for the generated client (base URL) and error messages
  src/*.test.ts(x)           Vitest + Testing Library tests (jsdom); setup in src/test/
  .env.example               client config: VITE_API_URL
mise.toml                    pinned tool versions (Java, bun, ktlint) and project tasks
.editorconfig                editor and ktlint settings
.prettierrc.json, .prettierignore   Prettier settings (client, API contract, docs)
redocly.yaml                 lint rules for the API contract
build.gradle.kts, settings.gradle.kts, gradlew   Gradle build (wrapper pins Gradle)
buildSrc/                    Gradle build logic: the server API generator task (pins openapi-generator)
Dockerfile                   client-build (bun) -> build (Gradle) -> runtime (JRE)
docker-compose.yml.example   app + PostgreSQL; copy to docker-compose.yml (gitignored)
```

### Stack

|          | Tool                                                | Version  | Pinned in                                                                                |
| -------- | --------------------------------------------------- | -------- | ---------------------------------------------------------------------------------------- |
| Runtime  | Java (Temurin)                                      | 27.0.1.1 | `mise.toml`, `Dockerfile`                                                                |
|          | bun                                                 | 1.5.0    | `mise.toml`, `Dockerfile`                                                                |
| Server   | Kotlin                                              | 2.5.0    | `build.gradle.kts`                                                                       |
|          | Spring Boot (Web MVC, Data JPA, Flyway, Validation) | 4.2.1    | `build.gradle.kts`                                                                       |
|          | Gradle                                              | 9.9.4    | `gradle/wrapper/gradle-wrapper.properties`                                               |
|          | openapi-generator (kotlin-spring)                   | 7.29.0   | `buildSrc/build.gradle.kts`                                                              |
|          | Swagger UI (`org.webjars:swagger-ui`, for `/docs`)  | 5.36.0   | `server/build.gradle.kts`                                                                |
|          | Spotless (+ ktlint 1.8.0)                           | 8.12.0   | `build.gradle.kts`, ktlint also in `mise.toml`                                           |
| Database | PostgreSQL                                          | 18       | `docker-compose.yml.example`, Testcontainers                                             |
| Client   | React                                               | 19.3     | `client/package.json`                                                                    |
|          | Vite                                                | 8.4      | `client/package.json`                                                                    |
|          | TypeScript                                          | 5.9.3    | `client/package.json` (5.9: openapi-ts and typescript-eslint don't support TypeScript 7) |
|          | Tailwind CSS                                        | 4.3      | `client/package.json`                                                                    |
|          | Zod                                                 | 4.6      | `client/package.json`                                                                    |
|          | @hey-api/openapi-ts                                 | 0.99.0   | `client/package.json`                                                                    |
|          | ESLint (+ typescript-eslint 8.77)                   | 10.17    | `client/package.json`                                                                    |
|          | Prettier                                            | 3.10.3   | `client/package.json`                                                                    |
|          | Redocly CLI                                         | 2.99.0   | `client/package.json`                                                                    |
|          | Vitest                                              | 5.1      | `client/package.json`                                                                    |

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

| Task                                                          | What it does                                                                                                                              |
| ------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| **Development**                                               |                                                                                                                                           |
| `mise run dev`                                                | Run the server and client together with hot reload (Ctrl-C stops both). See [Development](#development)                                   |
| `mise run dev:server`                                         | Server only, on :8080, restarting on Kotlin/resource changes                                                                              |
| `mise run dev:client`                                         | Client only, Vite on :5173, with hot module reload                                                                                        |
| **API contract** (see [docs/endpoints.md](docs/endpoints.md)) |                                                                                                                                           |
| `mise run generate`                                           | Generate server and client code from `api/openapi.yaml` (both of the below)                                                               |
| `mise run generate:server`                                    | Server interfaces and DTOs into `server/.../<feature>/api/`                                                                               |
| `mise run generate:client`                                    | Client fetchers, types and Zod schemas into `client/src/api/`                                                                             |
| `mise run check:generated`                                    | Fail if any generated code is out of date with the spec or was edited (both of the below)                                                 |
| `mise run check:generated:server`                             | Server only. Also fails if an `api/` folder holds hand-written files                                                                      |
| `mise run check:generated:client`                             | Client only. Also fails if `client/src/api/` holds files the generator didn't produce                                                     |
| **Checks** (see [docs/checks.md](docs/checks.md))             |                                                                                                                                           |
| `mise run check`                                              | Everything CI checks except the migration check: server, client and API contract. Run before pushing                                      |
| `mise run check:server`                                       | Server lint, formatting, generated code, tests and build                                                                                  |
| `mise run check:client`                                       | Client lint, formatting, generated code, tests and build                                                                                  |
| `mise run lint`                                               | All linters (the three below)                                                                                                             |
| `mise run lint:server`                                        | ktlint, plus Kotlin compiler warnings as errors                                                                                           |
| `mise run lint:client`                                        | ESLint (no warnings allowed), including the rules that force API calls through the generated fetchers                                     |
| `mise run lint:api`                                           | Redocly lint of `api/openapi.yaml` (rules in `redocly.yaml`)                                                                              |
| `mise run format`                                             | Fix formatting everywhere (the three below)                                                                                               |
| `mise run format:server`                                      | ktlint (Spotless) on Kotlin and Gradle scripts                                                                                            |
| `mise run format:client`                                      | Prettier on the client sources                                                                                                            |
| `mise run format:api`                                         | Prettier on the API contract, `redocly.yaml`, README, `docs/` and workflows                                                               |
| `mise run format:check`                                       | Check all formatting without changing files (the three below)                                                                             |
| `mise run format:check:server`                                | Check Kotlin formatting (shows what `format:server` would change)                                                                         |
| `mise run format:check:client`                                | Check client formatting                                                                                                                   |
| `mise run format:check:api`                                   | Check formatting of the API contract, `redocly.yaml`, README, `docs/` and workflows                                                       |
| `mise run test`                                               | Server and client tests, run in parallel                                                                                                  |
| `mise run test:server`                                        | Server tests (JUnit, `server/src/test`), including `ApiContractTest`. Needs Docker (Testcontainers)                                       |
| `mise run test:client`                                        | Client type check, then Vitest tests (`client/src/**/*.test.ts(x)`)                                                                       |
| **Build and run**                                             |                                                                                                                                           |
| `mise run build`                                              | Build the client, then the server jar with the client inside (`server/build/libs/server.jar`)                                             |
| `mise run build:client`                                       | Build only the client into `client/dist`                                                                                                  |
| `mise run build:server`                                       | Build only the jar (bundles `client/dist` if present, otherwise API-only)                                                                 |
| `mise run start`                                              | Run the built jar from `server/`, reading `server/.env`                                                                                   |
| **Clean**                                                     |                                                                                                                                           |
| `mise run clean`                                              | Delete server and client build output                                                                                                     |
| `mise run clean:server`                                       | Delete `server/build`                                                                                                                     |
| `mise run clean:client`                                       | Delete `client/dist`                                                                                                                      |
| **Docker**                                                    |                                                                                                                                           |
| `mise run docker:build`                                       | Build the production image `dnd-app` (see [Troubleshooting](#troubleshooting-build-cant-reach-the-network) if it can't reach the network) |
| `mise run docker:up`                                          | Build and start the stack with docker compose (needs `docker-compose.yml`, copied from the example)                                       |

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
- **API docs:** the dev tasks also set `DEBUG=true` for the server, so Swagger UI for
  `api/openapi.yaml` is at http://localhost:8080/docs. It's served by the server, so it's on
  :8080, not :5173.
- **Ports are fixed** (`strictPort`). If 5173 is taken, Vite exits instead of
  moving to another port, which would break the CORS origin.

### Updating tool versions

Change the version in `mise.toml` and run `mise install`. The Dockerfile pins
the same versions in `JAVA_VERSION` and `BUN_VERSION`, so update those too.
For Gradle, run `./gradlew wrapper --gradle-version <x.y.z>`.

Upgrading either API generator (openapi-generator in `buildSrc/build.gradle.kts`,
`@hey-api/openapi-ts` in `client/package.json`) changes the generated code: run
`mise run generate` and commit the result in the same change.

## API contract

**`api/openapi.yaml` is the single source of truth for the API.** It's the only
place endpoints, requests, responses and status codes are defined, and it's
written by hand. Everything else comes from it:

- **Server:** `mise run generate:server` generates a Kotlin interface and DTOs per feature
  (`server/.../health/api/HealthApi.kt`). Every interface must be implemented by a
  controller, and controllers declare no routes of their own.
- **Client:** `mise run generate:client` generates one fetcher per endpoint, plus TypeScript
  types and Zod schemas (`client/src/api/`). The client calls the API only through these
  fetchers, and they validate every response at runtime.

Generated code is committed and never edited by hand. Strict adherence to the
spec is enforced by the Kotlin and TypeScript compilers, `ApiContractTest`
(server routes must match the spec and come from the generated interfaces),
`mise run check:generated` (generated code must match the spec) and
`mise run lint:client` (no API calls that bypass the generated fetchers).

While `DEBUG=true`, browse and try out the contract at `/docs` (Swagger UI,
showing the same `api/openapi.yaml`). `/docs` is a static page, not an API
endpoint, so it isn't in the spec and `ApiContractTest` deliberately ignores it.

**To add, change or remove an endpoint, follow [docs/endpoints.md](docs/endpoints.md).**

## Checks and CI

Every pull request to `master` and every push to `master` runs four GitHub Actions
jobs, in parallel: **Build and Test** (builds, tests, Docker image), **Lint and
Format**, **Contract** (generated code matches the spec, `ApiContractTest`) and
**Migration Check** (Flyway migrations on a real PostgreSQL). Before pushing, run:

```sh
mise run format     # fix formatting
mise run check      # everything CI checks except the migration check
```

Linting and formatting cover the server (ktlint, compiler warnings), the client
(ESLint, Prettier) and the API contract (Redocly, Prettier); generated code is
excluded. **Details, rules and the CI jobs: [docs/checks.md](docs/checks.md).**

## Configuration

Each side has its own `.env.example`. Copy it to `.env` (gitignored) and edit:

```sh
cp server/.env.example server/.env
cp client/.env.example client/.env
```

| File          | Variable                                              | Default               | Meaning                                                                                                                                                                     |
| ------------- | ----------------------------------------------------- | --------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `server/.env` | `PORT`                                                | `8080`                | Port the server listens on                                                                                                                                                  |
| `server/.env` | `DEBUG`                                               | `false`               | Development mode. `true` serves Swagger UI at `/docs`. Keep it `false` in production. Spring Boot also prints its auto-configuration report and debug logs when it's `true` |
| `server/.env` | `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | `dnd` / `dnd` / `dnd` | Database name and credentials. The server connects with them, and compose's `db` service is created with them                                                               |
| `server/.env` | `DB_HOST` / `DB_PORT`                                 | `localhost` / `5432`  | Where the server finds PostgreSQL (compose overrides `DB_HOST` to `db`)                                                                                                     |
| `server/.env` | `CORS_ALLOWED_ORIGINS`                                | empty                 | Comma-separated browser origins allowed to call the API                                                                                                                     |
| `client/.env` | `VITE_API_URL`                                        | empty                 | Base URL of the server. Empty means same origin                                                                                                                             |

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
  schema, add a new file (`V2__add_something.sql`, ...). Never edit a migration once it's on
  `master`, and number new ones after `master`'s highest. The Migration Check CI job enforces both
  (see [docs/checks.md](docs/checks.md#migration-check)).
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

`/docs` (Swagger UI) is off unless the container gets `DEBUG=true`. Leave it off in production.

The image runs as a non-root user. Its healthcheck calls `/health`. Pass
`--build-arg VITE_API_URL=...` to bake a different server URL into the bundled client.

### Troubleshooting: build can't reach the network

If the Docker build fails with `UnknownHostException` (Gradle) or `bun install`
hangs, BuildKit's build network can't reach the internet on your host. Build on
the host network instead: `docker build --network=host ...`, or uncomment
`network: host` under `build:` in `docker-compose.yml`.
