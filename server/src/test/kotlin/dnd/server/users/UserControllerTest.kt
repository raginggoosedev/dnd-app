package dnd.server.users

import dnd.server.TestcontainersConfiguration
import dnd.server.auth.jwt.JwtTokenService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.data.repository.findByIdOrNull
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** GET /api/v1/me, with real HTTP requests against the running server. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserControllerTest(
    @param:Autowired private val users: UserRepository,
    @param:Autowired private val tokens: JwtTokenService,
) {
    @LocalServerPort
    private var port: Int = 0

    private val http = HttpClient.newHttpClient()

    private fun getMe(token: String? = null): HttpResponse<String> =
        http.send(
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port/api/v1/me"))
                .apply { token?.let { header("Authorization", "Bearer $it") } }
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    @Test
    fun `returns the current user's account for a valid token`() {
        // A user who has logged in: access tokens are only issued at login.
        val id =
            users
                .save(
                    User(
                        username = "me-endpoint-user",
                        email = "me-endpoint-user@example.test",
                        passwordHash = "not-a-real-hash",
                        lastLoginAt = Instant.parse("2026-12-30T12:34:56.789Z"),
                    ),
                ).id!!
        // Reload so timestamps are compared at the precision the database stores them.
        val stored = assertNotNull(users.findByIdOrNull(id))
        val token = tokens.issue(id).tokenValue

        val res = getMe(token)

        assertEquals(200, res.statusCode())
        assertContains(res.headers().firstValue("Content-Type").orElse(""), "application/json")
        val body = JsonMapper().readTree(res.body())
        assertEquals(setOf("username", "email", "lastLoginAt", "createdAt"), body.propertyNames().toSet())
        assertEquals("me-endpoint-user", body["username"].asString())
        assertEquals("me-endpoint-user@example.test", body["email"].asString())
        assertEquals(stored.lastLoginAt, Instant.parse(body["lastLoginAt"].asString()))
        assertEquals(stored.createdAt, Instant.parse(body["createdAt"].asString()))
    }

    @Test
    fun `requires a valid token`() {
        assertEquals(401, getMe().statusCode(), "no token")
        assertEquals(401, getMe("not-a-jwt").statusCode(), "malformed token")
    }
}
