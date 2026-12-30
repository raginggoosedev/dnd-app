package dnd.server.auth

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
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** POST /api/v1/auth/refresh, with real HTTP requests against the running server. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RefreshAccessTokenTest(
    @param:Autowired private val users: UserRepository,
    @param:Autowired private val refreshTokens: RefreshTokenRepository,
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

    private fun newUser(): User {
        // Usernames and emails are unique, and the database outlives a single test.
        val name = "refresh-user-${UUID.randomUUID().toString().take(8)}"
        return users.save(
            User(username = name, email = "$name@example.test", passwordHash = "not-a-real-hash", lastLoginAt = Instant.now()),
        )
    }

    /** A random opaque refresh token, as login would hand out. */
    private fun newRawToken(): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /** Stores a refresh token for [user] expiring at [expiresAt], and returns the raw token. */
    private fun storedToken(
        user: User,
        expiresAt: Instant,
    ): String {
        val raw = newRawToken()
        refreshTokens.save(RefreshToken(user = user, tokenHash = RefreshToken.hash(raw), expiresAt = expiresAt))
        return raw
    }

    @Test
    fun `rejects a missing or empty refresh cookie`() {
        assertEquals(401, refresh(cookie = null).statusCode())
        assertEquals(401, refresh(cookie = "refresh_token=").statusCode())
    }

    @Test
    fun `mints an access token for a valid refresh token`() {
        val user = newUser()
        val raw = storedToken(user, expiresAt = Instant.now().plus(Duration.ofDays(7)))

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
        val res = refresh("refresh_token=${newRawToken()}")

        assertEquals(401, res.statusCode())
    }

    @Test
    fun `rejects an expired refresh token`() {
        val raw = storedToken(newUser(), expiresAt = Instant.now().minus(Duration.ofMinutes(1)))

        val res = refresh("refresh_token=$raw")

        assertEquals(401, res.statusCode())
    }
}
