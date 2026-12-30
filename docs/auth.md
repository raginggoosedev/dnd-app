# Authentication and authorization

This guide describes how authentication works and how to protect new API endpoints.

## How authentication works

Authentication identifies the user making a request. Authorization determines
whether that user is allowed to perform the requested operation.

Spring Security handles JWT verification and establishes the authenticated identity
before protected controllers are invoked. Feature services are responsible for
resource-specific authorization, such as checking campaign membership or ownership.

### Access tokens

Access tokens are stateless JWTs signed with HS256 and contain only the following
claims:

| Claim | Meaning                       |
| ----- | ----------------------------- |
| `sub` | The authenticated user's UUID |
| `exp` | Expiration time               |
| `iat` | Issuance time                 |
| `iss` | Trusted token issuer          |
| `aud` | Intended API                  |

The server verifies the signature, expected algorithm, issuer, audience, timestamps
and UUID before trusting the token.

Tokens are signed, not encrypted, and must not contain passwords, private account
information or resource permissions. Access tokens are not stored in the database.

Authenticated API requests must include an access token:

```http
Authorization: Bearer <access-token>
```

### Token issuance

`JwtTokenService` issues signed access tokens associated with a user's UUID.
Tokens must only be issued after the caller has verified the user's credentials
or an authorized refresh session.

Spring Security's configured `JwtDecoder` handles token verification.

## Configuration

| Variable                | Default      | Description                   |
| ----------------------- | ------------ | ----------------------------- |
| `AUTH_JWT_SECRET`       | Required     | Base64-encoded signing secret |
| `AUTH_JWT_ISSUER`       | `dnd-server` | Trusted token issuer          |
| `AUTH_JWT_AUDIENCE`     | `dnd-api`    | Intended API                  |
| `AUTH_ACCESS_TOKEN_TTL` | `5m`         | Access token lifetime         |

Access token lifetimes must be between one second and fifteen minutes.

Generate a local development signing secret with:

```sh
export AUTH_JWT_SECRET="$(openssl rand -base64 32)"
```

The signing secret must contain at least 32 cryptographically random bytes.
The server refuses to start with a missing or invalid signing secret.

Supply the signing secret separately from `server/.env`, since that file is
also provided to PostgreSQL by Docker Compose.

## Protecting endpoints

**API endpoints are denied by default.** New application API routes belong
under `/api/v1/` and must have an explicit server-side access policy in
`SecurityConfig.kt`.

Spring Security protects the entire `/api/**` namespace, including future
API versions. The existing `GET /health` endpoint and client application
remain publicly accessible.

| Access policy  | Server-side requirement                                     |
| -------------- | ----------------------------------------------------------- |
| Public         | Explicitly allow unauthenticated access                     |
| Authenticated  | Require a valid access token                                |
| User-specific  | Verify the authenticated UUID against the resource's owner  |
| Group-specific | Verify current membership in the relevant group or campaign |
| Role-specific  | Verify the required role for the relevant resource          |

### Public endpoints

Declare the operation as public in `api/openapi.yaml` using `security: []`
and explicitly permit it in the API security configuration:

```kotlin
.requestMatchers(HttpMethod.GET, "/api/example")
.permitAll()
```

The signup and login endpoints introduced in issue #8 will also be public,
since users must be able to access them before obtaining an access token.
They must still enforce their applicable security protections, including
credential verification and CSRF protection.

### Authenticated endpoints

Bearer authentication is the default API contract requirement. Require
authentication in the API security configuration:

```kotlin
.requestMatchers(HttpMethod.GET, "/api/v1/example")
.authenticated()
```

Access policies must be registered before the final default-deny rule.

### User-specific endpoints

Inject `CurrentUser` to retrieve the authenticated user's UUID:

```kotlin
val userId = currentUser.requireId()
```

To restrict access to the owner of a resource:

```kotlin
currentUser.requireOwner(resource.ownerId)
```

The resource's owner must come from authoritative server-side data, not an
unverified request parameter.

### Group and role-specific endpoints

Feature services are responsible for checking group membership and
resource-specific roles.

For example, editing a campaign requires checking the authenticated user's
current role in that campaign against the relevant repository.

Never trust a user UUID, role or membership supplied by the client as proof
of authorization. Check permissions against authoritative server-side data,
and perform mutations only after authorization succeeds.

Spring Security method authorization is also enabled for feature-specific
authorization policies.

Role-based authorization is supported as a future extension where required.
No application-wide role hierarchy is currently implemented.

### Adding an endpoint

1. Define the endpoint in `api/openapi.yaml`, following
   [endpoints.md](endpoints.md). Bearer authentication is the default;
   use `security: []` only for explicitly public operations.

2. Run `mise run generate` to update both the server interfaces and client
   fetchers.

3. Register the server-side route policy in `SecurityConfig.kt` and
   implement the generated interface.

4. Apply resource-specific authorization where required.

5. Test allowed and denied requests, including requests from authenticated
   users who lack permission to perform the requested operation.

OpenAPI security declarations describe the contract; they do not enforce
authorization by themselves.

| Status             | Meaning                                                       |
| ------------------ | ------------------------------------------------------------- |
| `401 Unauthorized` | Authentication is missing, invalid or expired                 |
| `403 Forbidden`    | The caller is authenticated but lacks the required permission |

## Security

- **Signing keys:** inject the signing secret through protected deployment
  configuration. Never commit keys, include them in frontend configuration
  or log them. Replacing the key invalidates access tokens signed with the
  old key.
- **Token validation:** verify the signature, signing algorithm and all
  required claims before trusting the authenticated identity.
- **Authorization:** deny API access by default and verify resource-specific
  permissions using authoritative server-side data.
- **Transport:** use HTTPS in production.
- **Logging:** do not log credentials, token values or authentication
  headers.
- **Storage:** do not store access tokens or signing keys in the database.
- **Session management:** bearer-authenticated requests are stateless and
  do not require server-side HTTP sessions.

## Session lifecycle

The authentication infrastructure is provided by issue #7. Signup, login,
logout and refresh are implemented separately in issue #8, while the
authenticated user's account endpoint is implemented in issue #17.

The intended session architecture uses two token types:

| Token                        | Lifetime                  | Browser storage                 | Server storage            |
| ---------------------------- | ------------------------- | ------------------------------- | ------------------------- |
| Access token (JWT)           | 5 minutes by default      | Memory                          | None                      |
| Refresh token (opaque value) | Up to 24 hours from login | Secure, HttpOnly session cookie | Hash and session metadata |

Refresh tokens should be generated using a cryptographically secure random
source. Only token hashes and the metadata necessary for rotation, revocation
and expiration should be persisted.

Each successful refresh must atomically consume the previous refresh token
and issue a replacement. Reuse of a consumed token should revoke its session.

Access tokens remain stateless. Revoking a refresh session does not
individually invalidate previously issued access tokens, which may remain
valid until their expiration.

When implementing the session lifecycle:

- Store only salted Argon2id password hashes.
- Keep access tokens in memory rather than `localStorage` or `sessionStorage`.
- Store refresh tokens in host-only, `HttpOnly`, `Secure`, `SameSite=Strict`
  cookies restricted to the authentication path.
- Protect login and cookie-authenticated operations against CSRF before
  enabling them.
- Coordinate concurrent refresh operations to avoid consuming the same
  refresh token twice.
- Introduce refresh-session schema changes through a new Flyway migration.

CORS and header security policies are addressed separately in issue #20.
Rate limiting is addressed in issue #21.

## Checks

Test JWT issuance and validation, authenticated identity extraction,
ownership verification and endpoint access policies. Include negative cases
for invalid tokens, expired tokens and unauthorized resource access.

Run the existing project checks before pushing (see [checks.md](checks.md)):

```sh
mise run format:api
mise run check
```
