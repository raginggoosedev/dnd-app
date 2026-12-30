package dnd.server.auth.refresh

import dnd.server.TestcontainersConfiguration
import dnd.server.auth.jwt.JwtProperties
import dnd.server.users.User
import dnd.server.users.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.security.oauth2.jwt.JwtDecoder
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** POST /api/v1/auth/refresh, with real HTTP requests against the running server. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RefreshAccessTokenTest(
    @param:Autowired private val users: UserRepository,
    @param:Autowired private val refreshTokens: RefreshTokenRepository,
    @param:Autowired private val refreshTokenService: RefreshTokenService,
    @param:Autowired private val jwtDecoder: JwtDecoder,
    @param:Autowired private val jwtProperties: JwtProperties,
) {
    @LocalServerPort
    private var port: Int = 0

    private val http = HttpClient.newHttpClient()

    /** Sends the refresh request, with `Cookie: <cookie>` if given. */
    private fun refresh(cookie: String? = null): HttpResponse<String> {
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port/api/v1/auth/refresh"))
                .POST(HttpRequest.BodyPublishers.noBody())
        if (cookie != null) request.header("Cookie", cookie)
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    /**
     * Saves a user named [name]. Usernames and emails are unique and the database is
     * shared by every test in a run, so each test passes a name no other test uses.
     */
    private fun newUser(name: String): User =
        users.save(
            User(username = name, email = "$name@example.test", passwordHash = "not-a-real-hash", lastLoginAt = Instant.now()),
        )

    @Test
    fun `rejects a missing or empty refresh cookie`() {
        assertEquals(401, refresh(cookie = null).statusCode())
        assertEquals(401, refresh(cookie = "refresh_token=").statusCode())
    }

    @Test
    fun `mints an access token for a valid refresh token`() {
        val user = newUser("refresh-valid-token-user")
        val raw = refreshTokenService.issue(user.id!!)

        val res = refresh("refresh_token=$raw")

        assertEquals(200, res.statusCode())
        assertContains(res.headers().firstValue("Content-Type").orElse(""), "application/json")
        val body = JsonMapper().readTree(res.body())
        assertEquals(setOf("accessToken", "expiresIn"), body.propertyNames().toSet())

        // Decoding with the server's own decoder checks the signature, issuer,
        // audience and expiry, exactly as an API request would.
        val jwt = jwtDecoder.decode(body["accessToken"].asString())
        assertEquals(user.id.toString(), jwt.subject)
        val issuedAt = assertNotNull(jwt.issuedAt)
        val expiresAt = assertNotNull(jwt.expiresAt)
        // expiresIn must describe the token actually returned, and match the configured lifetime.
        assertEquals(Duration.between(issuedAt, expiresAt).seconds, body["expiresIn"].asLong())
        assertEquals(jwtProperties.accessTokenTtl.seconds, body["expiresIn"].asLong())
    }

    @Test
    fun `rejects a refresh token that doesn't exist`() {
        // Never stored by any test.
        val res = refresh("refresh_token=unknown-refresh-token")

        assertEquals(401, res.statusCode())
    }

    @Test
    fun `rejects an expired refresh token`() {
        // issue() always sets a future expiry, so store an already-expired token directly.
        val raw = "expired-refresh-token"
        val expiresAt = Instant.now().minus(Duration.ofMinutes(1))
        val user = newUser("refresh-expired-token-user")
        refreshTokens.save(RefreshToken(user = user, tokenHash = refreshTokenService.hash(raw), expiresAt = expiresAt))

        val res = refresh("refresh_token=$raw")

        assertEquals(401, res.statusCode())
    }
}
