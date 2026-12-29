# Authentication and authorization

This guide describes how authentication works and how to protect new API endpoints. This is the intended design for Auth \#7; the functionality has not been implemented yet.

## How authentication works

Authentication identifies the user making a request. Authorization determines whether that user is allowed to perform the requested operation.

Spring Security handles JWT verification and establishes the authenticated identity before protected controllers are invoked. Feature services are responsible for resource-specific authorization, such as checking campaign membership or ownership.

Two types of tokens are used:

| Token                               | Lifetime                  | Browser storage                 | Server storage            |
| ----------------------------------- | ------------------------- | ------------------------------- | ------------------------- |
| Access token (JWT)                  | 5 minutes                 | Memory                          | None                      |
| Refresh token (random opaque value) | Up to 24 hours from login | Secure, HttpOnly session cookie | Hash and session metadata |

### Access tokens

Access tokens are signed with HS256 and contain only the following claims:

| Claim | Meaning                       |
| ----- | ----------------------------- |
| `sub` | The authenticated user's UUID |
| `exp` | Expiration time               |
| `iat` | Issuance time                 |
| `iss` | Trusted token issuer          |
| `aud` | Intended API                  |

The server verifies the signature, expected algorithm, issuer, audience, timestamps and UUID before trusting the token. Tokens must not contain passwords, private account information or resource permissions.

The generated API client sends the access token with protected requests:

```
Authorization: Bearer <access-token>
```

### Refresh tokens

Refresh tokens are generated using a cryptographically secure random source. The database retains only their hashes, associated user UUIDs, session identifiers, expiration times and rotation/revocation state. Raw refresh tokens are never persisted on the server.

Each successful refresh atomically consumes the old token and issues a new one. Reusing a consumed token revokes its session. Rotation records are retained for replay detection until the session expires, after which they can be removed.

This keeps ordinary JWT verification stateless while allowing refresh sessions to be revoked.

## Session lifecycle

| Endpoint                 | Authentication      | Behaviour                                                             |
| ------------------------ | ------------------- | --------------------------------------------------------------------- |
| `POST /api/auth/login`   | Account credentials | Verify the password, issue an access token and set the refresh cookie |
| `POST /api/auth/refresh` | Refresh cookie      | Validate and rotate the refresh token, issue a new access token       |
| `POST /api/auth/logout`  | Refresh cookie      | Revoke the refresh session and clear the cookie                       |
| `GET /api/auth/me`       | Access token        | Return the authenticated user's public account details                |

The client refreshes when needed, including when restoring a session after a page reload. Concurrent refreshes must be coordinated across requests and browser tabs to avoid consuming the same refresh token twice. If the session is rejected as invalid or expired, the client clears its authentication state and requires the user to log in again.

Logging out revokes the refresh session and clears the client's access token. An already-issued access token is not individually revoked and can remain valid until its short expiration time (subject to the verifier's clock tolerance).

## Protecting endpoints

**API endpoints are denied by default.** New API routes belong under `/api/` and must have an explicit server-side access policy. The existing `GET /health` endpoint and the client application remain publicly accessible.

| Access policy  | Server-side requirement                                     |
| -------------- | ----------------------------------------------------------- |
| Public         | Explicitly allow unauthenticated access                     |
| Authenticated  | Require a valid access token                                |
| User-specific  | Verify the authenticated UUID against the resource's owner  |
| Group-specific | Verify current membership in the relevant group or campaign |
| Role-specific  | Verify the required role for the relevant resource          |

For example, editing a user profile requires verifying that the authenticated user's UUID matches the profile's owner. Editing a campaign requires checking the user's current role in that campaign.

Never trust a user UUID, role or membership supplied by the client as proof of authorization. Check permissions against authoritative server-side data, and perform mutations only after authorization succeeds. A valid token alone is not sufficient to access another user's resources.

### Adding an endpoint

1. Define the endpoint in `api/openapi.yaml`, following [endpoints.md](endpoints.md). Bearer authentication is the default; use `security: []` only for explicitly public operations. Refresh and logout declare their cookie-based authentication separately.

2. Run `mise run generate` to update both the server interfaces and client fetchers.

3. Register the server-side route policy and implement the generated interface.

4. Apply resource-specific authorization in the feature service where required.

5. Test allowed and denied requests, including requests from an authenticated user who does not own or belong to the resource.

OpenAPI security declarations describe the contract; they do not enforce authorization by themselves.

| Status                  | Meaning                                                        |
| ----------------------- | -------------------------------------------------------------- |
| `401 Unauthorized`      | Authentication is missing, invalid or expired                  |
| `403 Forbidden`         | The caller is authenticated but lacks the required permission  |
| `404 Not Found`         | The resource is absent, or its existence must not be disclosed |
| `429 Too Many Requests` | An authentication rate limit has been exceeded                 |

## Security and configuration

- **Signing keys:** inject a randomly generated secret of at least 256 bits through protected deployment configuration. Never commit keys, include them in frontend configuration or log them. The server must refuse to start with a missing or invalid key. Replacing the key invalidates access tokens signed with the old key.

- **Passwords:** store only salted Argon2id password hashes. Use generic login failure responses, bounded inputs and rate limiting.

- **Browser storage:** never use `localStorage` or `sessionStorage` for tokens. Keep access tokens in memory and refresh tokens in a host-only, `HttpOnly`, `Secure`, `SameSite=Strict` cookie restricted to the authentication path.

- **Transport:** use HTTPS in production. Protect login and cookie-authenticated operations against CSRF. Allow credentials only from explicitly configured trusted origins when the client and API are hosted separately.

- **Logging and caching:** do not log credentials, token values or authentication headers. Authentication responses containing credentials must not be cached.

- **Database:** do not store access tokens, plaintext refresh tokens or signing keys. Add refresh-session schema changes using a new Flyway migration.

## Checks

Test token validation, endpoint access policies, refresh rotation and reuse, session expiration, logout, cookie/CSRF protections and client renewal failures. Include negative cases for unauthorized resource access.

Run the existing project checks before pushing (see [checks.md](checks.md)):

```
mise run format:api
mise run check
```
