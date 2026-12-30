# Checks and CI

Every pull request to `master` and every push to `master` runs four GitHub Actions
jobs. All four must pass to merge. Run the same checks locally before pushing:

```sh
mise run check      # everything CI checks except the migration check
mise run format     # fix formatting first, if check reports any
```

## Git etiquette

- **Branches and PRs.** For each ticket, branch from `master` and name the branch
  `<ticket-number>-<short-description>` (e.g. `23-git-etiquette`). Keep the PR focused
  on that ticket and coordinate with anyone editing the same files.
- **Conventional Commits.** Use `type: summary` or `type(scope): summary` for commit
  messages and PR titles, e.g. `docs: explain branch naming` or `fix(client): show API errors`.
- **Squashing.** Once checks pass, use **Squash and merge** to combine the PR's commits
  into one on `master`. Check that the final commit title describes the whole change.

## Local checks (mise)

| Task                    | Runs                                                                                          |
| ----------------------- | --------------------------------------------------------------------------------------------- |
| `mise run check`        | `check:server`, `check:client`, `lint:api` and `format:check:api`                             |
| `mise run check:server` | `lint:server`, `format:check:server`, `check:generated:server`, `test:server`, `build:server` |
| `mise run check:client` | `lint:client`, `format:check:client`, `check:generated:client`, `test:client`, `build:client` |

Each `check` task runs its parts one after another, **keeps going after a failure**, and
lists every failure at the end, so one run shows everything to fix. Two things to know:

- **Nothing is reformatted**, but the generated-code checks regenerate stale generated code
  in place (the same as `mise run generate`), so commit what they produce.
- **The migration check isn't included.** It needs a PostgreSQL service and a checkout of
  `master`, so it only runs in CI (see [Migration Check](#migration-check)).

## Linting

| Area                              | Tool                                                  | Task          | Config                                               |
| --------------------------------- | ----------------------------------------------------- | ------------- | ---------------------------------------------------- |
| Server (Kotlin, Gradle scripts)   | ktlint 1.8.0, plus Kotlin compiler warnings as errors | `lint:server` | `.editorconfig` (`ktlint_official`, line length 140) |
| Client (TypeScript)               | ESLint 10 with typescript-eslint, no warnings allowed | `lint:client` | `client/eslint.config.js`                            |
| API contract (`api/openapi.yaml`) | Redocly CLI 2.99                                      | `lint:api`    | `redocly.yaml`                                       |

`mise run lint` runs all three.

- **ktlint** prints one line per violation with the file, line, reason and rule, e.g.
  `ServerTest.kt:21:1: Class body should not start with blank line (standard:no-empty-first-line-in-class-body)`.
  Most violations are fixed automatically by `mise run format:server`.
- **Compiler warnings** fail `lint:server` (and CI) through `-PwarningsAsErrors`, but not
  ordinary builds, so a stray warning doesn't break `mise run dev`. Kotlin's K2 compiler
  no longer reports unused variables; the IDE does.
- **ESLint** includes the API contract rules described in
  [endpoints.md](endpoints.md#rules): no raw `fetch`, `XMLHttpRequest` or `axios`, no deep
  imports from `./api`, no `any`, no `@ts-*` comments.

### API contract lint rules

`redocly.yaml` extends Redocly's `recommended-strict` rules (every rule is an error) and adds:

- **Descriptions everywhere:** every operation, parameter, tag, response, schema in
  `components/schemas`, and schema property.
- **Exactly one tag per operation,** defined under `tags`, and named as a single word of
  letters and digits. The tag becomes the server's feature package (`Health` →
  `dnd.server.health.api`).
- **A schema on every `application/json`** request and response body.
- **Schema names ending in `Request` or `Response`** (`CreateUserRequest`, `UserResponse`),
  so they never clash with entity names like `User`.

Switched off: `info-license` (the project is unlicensed) and `operation-4xx-response`
(document the status codes an endpoint really returns; `GET /health` has no 4xx).

## Formatting

| Area                                                           | Tool                           | Fix             | Check                 |
| -------------------------------------------------------------- | ------------------------------ | --------------- | --------------------- |
| Kotlin and Gradle scripts                                      | ktlint 1.8.0 via Spotless 8.12 | `format:server` | `format:check:server` |
| Client sources                                                 | Prettier 3.10                  | `format:client` | `format:check:client` |
| `api/openapi.yaml`, `redocly.yaml`, README, `docs/`, workflows | Prettier 3.10                  | `format:api`    | `format:check:api`    |

`mise run format` fixes everything; `mise run format:check` checks everything without
changing files. Prettier's settings are in `.prettierrc.json` (line width 120) and
`.prettierignore`. The ktlint version is pinned twice, in `mise.toml` (for linting) and
`build.gradle.kts` (for Spotless): keep them the same so lint and format agree.

## Generated code

Generated code (`server/.../<feature>/api/` and `client/src/api/`) is excluded from all
linting and formatting. It's checked instead by `check:generated`, which regenerates it and
fails if anything differs from what's committed.

**If generated code causes a compiler warning or a lint problem, fix the generator, never
the warning.** Don't suppress warnings or relax rules for generated code:

- **Server:** openapi-generator supports custom templates. Copy only the template that needs
  changing from the generator's `kotlin-spring` templates (for the pinned version in
  `buildSrc/build.gradle.kts`) into the repo, point `GenerateServerApi` at that folder, and
  edit the copy. When upgrading the generator, compare overridden templates with the new
  upstream ones.
- **Client:** adjust the openapi-ts plugin settings in `client/openapi-ts.config.ts`.

## CI jobs

All four run in parallel, in `.github/workflows/`. Tools come from `mise.toml`
(`jdx/mise-action`); Gradle and bun downloads are cached between runs. A newer push to the
same branch cancels the run it replaces.

| Job                 | File                  | Checks                                                                                                                                                   |
| ------------------- | --------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Build and Test**  | `build-test.yml`      | `mise run build`, server tests (incl. `ApiContractTest`, Postgres via Testcontainers), client tests, and the production Docker image (built, not pushed) |
| **Lint and Format** | `lint-format.yml`     | `lint:server`, `lint:client`, `lint:api`, `format:check:server`, `format:check:client`, `format:check:api`                                               |
| **Contract**        | `contract.yml`        | `check:generated:server`, `check:generated:client`, and `ApiContractTest` on its own                                                                     |
| **Migration Check** | `migration-check.yml` | Flyway migrations on a real PostgreSQL 18: fresh install, upgrade from `master`, entities match the schema                                               |

Each step runs even if an earlier one failed, so one run reports everything. Failed server
tests upload their HTML report as an artifact. To reproduce a failure locally, run the
step's `mise run …` command.

### Migration Check

1. **Fresh install:** every migration applied to an empty database.
2. **Upgrade:** `master`'s migrations first (what an existing database already has), then
   this branch's on top. On pull requests, GitHub checks out the branch merged with
   `master`, so this is what deploying the merge would do.
3. **Entities match:** the server starts against the upgraded database with Flyway off,
   so only Hibernate's startup check (`ddl-auto: validate`) runs.

This enforces the migration rules:

- **Never edit a migration once it's on `master`.** Flyway stores each applied migration's
  checksum and refuses to continue if the file changed. Add a new migration instead.
- **New migrations must be numbered after `master`'s highest.** Flyway refuses a new
  migration numbered below one already applied (for example, two branches both adding
  `V2__…`: whichever merges second renumbers).
- **Entities and migrations must agree.** A changed entity needs a migration, and vice versa.

## Required checks

Merging is blocked only once the four jobs are required in GitHub: a repository admin adds
them as required status checks in a branch protection rule (or ruleset) for `master`. GitHub
lists them by job name: **Build and test**, **Lint and format**, **API contract** and
**Migration check**.

## Writing mise task scripts

Multi-line task scripts in `mise.toml` run with `sh`, which is bash on some machines but
dash on GitHub's Ubuntu runners. Keep them POSIX: no `<(...)`, `[[ ]]`, arrays or other
bash-only syntax.
