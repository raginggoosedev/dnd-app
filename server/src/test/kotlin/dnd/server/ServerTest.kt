package dnd.server

import dnd.server.auth.jwt.JwtTokenService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Uses the stand-in bundle in src/test/resources/static. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["app.cors.allowed-origins=https://client.example"],
)
class ServerTest {
    @LocalServerPort
    private var port: Int = 0

    private val http = HttpClient.newHttpClient()

    private fun get(
        path: String,
        origin: String? = null,
        token: String? = null,
    ): HttpResponse<String> {
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port$path"))
                .apply {
                    origin?.let { header("Origin", it) }
                    token?.let { header("Authorization", "Bearer $it") }
                }.GET()
                .build()

        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    @Autowired
    private lateinit var tokens: JwtTokenService

    @Test
    fun `public health returns ok as json without token`() {
        val res = get("/health")
        assertEquals(200, res.statusCode())
        assertContains(res.headers().firstValue("Content-Type").orElse(""), "application/json")
        assertContains(res.body(), "\"status\":\"ok\"")
    }

    @Test
    fun `root and client routes serve index html without token`() {
        for (path in listOf("/", "/campaigns", "/campaigns/42/notes")) {
            val res = get(path)
            assertEquals(200, res.statusCode(), path)
            assertContains(res.body(), "test bundle", message = path)
        }
    }

    @Test
    fun `public root ignores invalid bearer token`() {
        val res = get("/", token = "invalid-token")

        assertEquals(200, res.statusCode())
        assertContains(res.body(), "test bundle")
    }

    @Test
    fun `undeclared API endpoint rejects invalid token`() {
        val res = get("/api/v1/undeclared", token = "invalid-token")

        assertEquals(401, res.statusCode())
    }

    @Test
    fun `real static files are served and missing ones are 404`() {
        assertContains(get("/assets/app.js").body(), "asset")
        assertEquals(404, get("/assets/missing.js").statusCode())
    }

    @Test
    fun `configured origins get cors headers`() {
        val allowed = get("/health", origin = "https://client.example")
        assertEquals("https://client.example", allowed.headers().firstValue("Access-Control-Allow-Origin").orElse(null))
        val other = get("/health", origin = "https://evil.example")
        assertEquals(403, other.statusCode())
    }

    @Test
    fun `public health ignores invalid bearer token`() {
        val res = get("/health", token = "invalid-token")

        assertEquals(200, res.statusCode())
    }

    @Test
    fun `undeclared API endpoint is denied without authentication`() {
        val res = get("/api/undeclared")

        assertEquals(401, res.statusCode())
    }

    @Test
    fun `undeclared API endpoint is denied with authentication`() {
        val token = tokens.issue(UUID.randomUUID()).tokenValue

        val res = get("/api/undeclared", token = token)

        assertEquals(403, res.statusCode())
        assertFalse(res.headers().firstValue("Set-Cookie").isPresent)
    }
}
