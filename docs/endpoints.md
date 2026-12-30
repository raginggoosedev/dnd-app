# Working with API endpoints

This guide covers how to add, change and remove API endpoints, and the rules
that keep the server and client in agreement with each other.

## The rule: one source of truth

**`api/openapi.yaml` is the only place the API is defined.** Every endpoint,
request, response and status code is written there by hand, and nowhere else.
Everything else is either generated from it or checked against it:

```
                          api/openapi.yaml   (hand-written, the only definition)
                                 │
            mise run generate    │    (generate:server + generate:client)
                ┌────────────────┴────────────────┐
                ▼                                 ▼
server/src/main/kotlin/dnd/server/      client/src/api/
  <feature>/api/                          sdk.gen.ts    one fetcher per operation
    <Feature>Api.kt   interface           types.gen.ts  TypeScript types
    <Schema>.kt       DTOs                zod.gen.ts    Zod schemas
  common/api/         shared DTOs         client/, core/  the fetch client itself
                │                                 │
                ▼                                 ▼
  hand-written controllers               hand-written components
  implement the interfaces               call the generated fetchers
```

The generated code is committed. You never write a route, a request/response
type or a fetch call by hand. If the API needs to change, change the spec and
regenerate.

## Browsing the contract

When the server runs with `DEBUG=true` (on by default under `mise run dev`),
http://localhost:8080/docs shows Swagger UI for `api/openapi.yaml`: every
endpoint, its parameters, request and response schemas, and status codes.

- It shows the spec as built into the running server. After editing
  `api/openapi.yaml`, it updates once the server restarts, which `mise run dev`
  does automatically.
- **"Try it out" sends real requests** to the running server, so once write endpoints
  exist, it changes real data.
- It's for development only: with `DEBUG=false` (the default, and what production
  uses) nothing is served at `/docs`.

## Rules

1. **Never edit generated code.** Every generated file starts with
   `// Generated from api/openapi.yaml by mise run generate:<side>. Do not edit.`
   Your changes would be overwritten on the next run, and `mise run check:generated`
   fails as soon as generated code differs from what the spec produces.
2. **Never put hand-written files in generated folders.** On the server those are the
   `api/` folders (`server/src/main/kotlin/dnd/server/<feature>/api/`). On the client it's
   `client/src/api/`, which is wiped on every run. Controllers and helpers live next to
   them, never inside them.
3. **Every generated server interface must be implemented,** by a controller that
   implements the interface (`class HealthController : HealthApi`), overrides its methods,
   and declares **no routes of its own**. No `@GetMapping`, `@PostMapping` or
   `@RequestMapping` in controllers: routes come only from the generated interfaces.
4. **Controllers return the generated DTOs,** never entities. Map entities to DTOs in the
   feature folder (for example `fun User.toResponse() = UserResponse(...)`). This also
   guarantees fields such as `passwordHash` can't leak into responses.
5. **The client calls the API only through the generated fetchers,** imported from
   `./api`: `import { getHealth } from "./api"`. No `fetch`, `XMLHttpRequest` or `axios`,
   and no imports from inside `./api` (`./api/client.gen`, `./api/client/...`). The raw
   client accepts any URL, with no types or validation. Only `src/api-client.ts`, which
   configures the client, may import those internals.
6. **No escaping the type checker** around API code: no `any`, `@ts-ignore`,
   `@ts-expect-error` or `@ts-nocheck`.
7. **Commit the spec, the generated code and the implementation together,** in one PR.

## Spec conventions

| Convention                                                                                    | Why                                                                                                                                                       |
| --------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Every operation has **exactly one tag**, a single word (`Health`, `Users`, `Campaigns`)       | The tag decides the server feature package: `Users` → `dnd.server.users.api`, interface `UsersApi`. Server generation fails without exactly one valid tag |
| Every operation has a **unique `operationId`** in camelCase (`getUser`, `createCampaign`)     | It becomes the interface method on the server and the fetcher name on the client                                                                          |
| **Document every status code** the endpoint can return, and give every JSON response a schema | The contract is only as complete as what's written down                                                                                                   |
| Name schemas with a **`Request`/`Response` suffix** (`CreateUserRequest`, `UserResponse`)     | Keeps them distinct from entity names (`User`). A schema called `User` would generate a class with the same name as the entity                            |
| Mark public endpoints with **`security: []`**                                                 | Records explicitly that they need no authentication                                                                                                       |
| Put schemas in **`components/schemas`** and reference them with `$ref`                        | Generates named, reusable types and DTOs                                                                                                                  |

Schemas used by one feature's operations are generated into that feature's
`api/` folder. Schemas used by several features go to `common/api/`.

New application API endpoints must use `/api/v1/`. Future breaking API
revisions may introduce `/api/v2/` or subsequent versions.

The existing `/health` infrastructure endpoint is exempt from versioning.

See [auth.md](auth.md) for authentication and authorization requirements.

## Adding an endpoint

Example: `GET /users/{id}`, returning a user.

### 1. Write it in the spec

```yaml
# api/openapi.yaml
tags:
  - name: Users
    description: User accounts

paths:
  /users/{id}:
    get:
      tags: [Users]
      operationId: getUser
      summary: Get a user by id
      parameters:
        - name: id
          in: path
          required: true
          schema: { type: string, format: uuid }
      responses:
        "200":
          description: The user.
          content:
            application/json:
              schema: { $ref: "#/components/schemas/UserResponse" }
        "404":
          description: No user with this id.

components:
  schemas:
    UserResponse:
      type: object
      required: [id, username, createdAt]
      properties:
        id: { type: string, format: uuid }
        username: { type: string, maxLength: 50 }
        createdAt: { type: string, format: date-time }
```

### 2. Generate

```sh
mise run generate          # both sides; or generate:server / generate:client
```

Tip: open http://localhost:8080/docs to check the new operation reads the way
you intended before implementing it.

This produces:

- **Server:** `users/api/UsersApi.kt` (with `fun getUser(id: UUID): UserResponse`) and
  `users/api/UserResponse.kt`.
- **Client:** a `getUser` fetcher, a `UserResponse` type and a `zUserResponse` schema
  in `client/src/api/`.

### 3. Implement it on the server

The server tests fail until you do: `ApiContractTest` reports `GET /users/{id}` as
"in the contract but not implemented".

```kotlin
// server/src/main/kotlin/dnd/server/users/UsersController.kt
@RestController
class UsersController(private val users: UserRepository) : UsersApi {

    override fun getUser(id: UUID): UserResponse =
        users.findByIdOrNull(id)?.toResponse()
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
}

// server/src/main/kotlin/dnd/server/users/UserMappers.kt
fun User.toResponse() = UserResponse(
    id = id!!,
    username = username,
    createdAt = createdAt.atOffset(ZoneOffset.UTC),
)
```

### 4. Use it on the client

```tsx
import { getUser, type UserResponse } from "./api";
import { apiErrorMessage } from "./api-client";

const { data } = await getUser({ path: { id }, throwOnError: true });
// data: UserResponse. The response was already validated against zUserResponse.
```

Pass `throwOnError: true` so the result is typed as the success body. Failures
throw. Turn them into a message with `apiErrorMessage(error)`.

### 5. Test it

- **Server:** add a test that calls the endpoint. `ApiContractTest` already covers that
  the route exists and comes from `UsersApi`.
- **Client:** mock `fetch`, not the generated fetcher, so the real client and its Zod
  validation run. Type the fixtures against the generated types, so they stop compiling
  when the contract changes. Mocked responses need a JSON `Content-Type`, or the client
  skips parsing and validation:

  ```ts
  const user = { id: "…", username: "alice", createdAt: "2026-01-01T00:00:00Z" } satisfies UserResponse;
  vi.stubGlobal(
    "fetch",
    vi.fn().mockResolvedValue(new Response(JSON.stringify(user), { headers: { "Content-Type": "application/json" } })),
  );
  ```

### 6. Check and commit

```sh
mise run check:generated   # generated code matches the spec
mise run lint:client       # no bypassing the generated fetchers
mise run test              # server (incl. ApiContractTest) and client tests
```

Commit `api/openapi.yaml`, the generated files and your implementation together.

## Changing an endpoint

1. Edit the operation or schema in `api/openapi.yaml`.
2. `mise run generate`.
3. Fix what the compilers report. That's the point: both sides now disagree with the
   new contract until you update them.
   - **Server:** controllers and mappers stop compiling when a DTO or method signature
     changes. A changed path or method fails `ApiContractTest`.
   - **Client:** `tsc` (`mise run test:client`) flags every call and fixture that no
     longer matches.
4. Run the checks and commit everything together.

**Mind clients already running the old code.** Browser tabs left open during a deploy
keep using the previous client until they're refreshed.

- **Adding an optional response field** is safe: the client's Zod schemas ignore unknown
  fields.
- **Removing or renaming a field, or making it required,** breaks old clients: their
  validation fails. Prefer adding a new field first, then removing the old one in a
  later release.

## Removing an endpoint

1. Delete the operation from `api/openapi.yaml`, plus any schemas only it used.
2. `mise run generate`. The server's generated files for it are deleted (and its
   `api/` folder, if now empty). The client's fetcher and types disappear.
3. Delete the controller method, or the whole controller, plus any mappers it used.
   Until you do, the server doesn't compile: its `override` no longer overrides anything.
4. Remove the client calls. `tsc` lists every one, because their imports no longer exist.
5. Run the checks and commit everything together.

## What enforces this

| Check                                                    | Command                           | Catches                                                                                                                |
| -------------------------------------------------------- | --------------------------------- | ---------------------------------------------------------------------------------------------------------------------- |
| Kotlin compiler                                          | `mise run test:server`, `build`   | Controllers that don't match their generated interface: missing methods, wrong parameter or return types               |
| `ApiContractTest`: routes match the contract             | `mise run test:server`            | Spec endpoints with no implementation, and implemented endpoints that aren't in the spec                               |
| `ApiContractTest`: routes come from generated interfaces | `mise run test:server`            | Controllers declaring their own routes instead of implementing the generated interface                                 |
| Server drift check                                       | `mise run check:generated:server` | Spec changed without regenerating, edited generated files, hand-written files in `api/` folders                        |
| Client drift check                                       | `mise run check:generated:client` | Spec changed without regenerating, edited generated files, stray files in `client/src/api/`                            |
| ESLint                                                   | `mise run lint:client`            | Raw `fetch`/`XMLHttpRequest`/`axios`, deep imports from `./api`, `any`, `@ts-*` comments                               |
| TypeScript (`tsc`)                                       | `mise run test:client`            | Calls and fixtures that don't match the generated types                                                                |
| Zod, at runtime                                          | (in every fetcher)                | Responses from the real server that don't match the contract. The page shows "Response doesn't match the API contract" |

Run them all before opening a PR:

```sh
mise run check:generated && mise run lint:client && mise run test
```

### Known limits

- **Status code completeness** relies on review: no tool can tell which errors an endpoint
  can really return.
- **Error response bodies** (4xx/5xx) aren't validated by Zod on the client.
- **The spec itself isn't linted yet.** Both generators still reject a structurally invalid spec.
- **Server responses aren't validated against the spec in tests yet.** The Kotlin types
  match, but serialization settings and error handlers aren't checked.

## Troubleshooting

- **The page says "Response doesn't match the API contract".** The real response failed
  Zod validation. Compare it (for example `curl localhost:8080/health`) with the schema in
  `client/src/api/zod.gen.ts`. Either the server is wrong, or the spec is too strict or
  too loose.
- **The page on :8080 doesn't reflect a client change.** :8080 serves the last build in
  `client/dist`. Use :5173 (`mise run dev`) during development, or `mise run build:client`.
- **`check:generated` fails.** Run `mise run generate` and commit the result. If you
  edited a generated file, move the change into the spec, or into hand-written code
  next to the generated folder.
- **`lint:client` reports `fetch` or an `./api/...` import.** Call the generated fetcher
  from `./api` instead. If the endpoint doesn't exist yet, add it to the spec first.
- **`/docs` shows the client app or returns 404.** The running server doesn't have
  `DEBUG=true`. Set it in `server/.env` (not `server/.env.example`), or use `mise run dev`,
  which sets it for you, then restart the server. `mise run start` reads `server/.env`.
