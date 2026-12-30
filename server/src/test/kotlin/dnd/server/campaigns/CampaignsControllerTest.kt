package dnd.server.campaigns

import dnd.server.TestcontainersConfiguration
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
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** GET /api/v1/campaigns/{id}, with real HTTP requests against the running server. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CampaignsControllerTest(
    @param:Autowired private val campaigns: CampaignRepository,
) {
    @LocalServerPort
    private var port: Int = 0

    private val http = HttpClient.newHttpClient()

    private fun get(path: String): HttpResponse<String> =
        http.send(
            HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).GET().build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    @Test
    fun `returns the campaign with all its fields`() {
        val id = campaigns.save(Campaign(owner = null, name = "Curse of Strahd", description = "Gothic horror in Barovia.")).id!!
        // Reload so timestamps are compared at the precision the database stores them.
        val stored = assertNotNull(campaigns.findByIdOrNull(id))

        val res = get("/api/v1/campaigns/$id")

        assertEquals(200, res.statusCode())
        assertContains(res.headers().firstValue("Content-Type").orElse(""), "application/json")
        val body = JsonMapper().readTree(res.body())
        assertEquals(setOf("id", "name", "description", "createdAt", "updatedAt"), body.propertyNames().toSet())
        assertEquals(id.toString(), body["id"].asString())
        assertEquals("Curse of Strahd", body["name"].asString())
        assertEquals("Gothic horror in Barovia.", body["description"].asString())
        assertEquals(stored.createdAt, Instant.parse(body["createdAt"].asString()))
        assertEquals(stored.updatedAt, Instant.parse(body["updatedAt"].asString()))
    }

    @Test
    fun `returns 404 for an ID that doesn't exist`() {
        // A fixed, well-formed UUID that no test inserts, so it reaches the controller (not a 400).
        val missingId = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7")

        val res = get("/api/v1/campaigns/$missingId")

        assertEquals(404, res.statusCode())
    }

    @Test
    fun `doesn't require an access token`() {
        val id = campaigns.save(Campaign(owner = null, name = "Lost Mine of Phandelver", description = "A starter adventure.")).id!!

        // get() sends no Authorization header.
        val res = get("/api/v1/campaigns/$id")

        assertEquals(200, res.statusCode())
        assertEquals(false, res.headers().firstValue("WWW-Authenticate").isPresent, "no bearer challenge expected")
    }

    @Test
    fun `returns 400 for a malformed ID`() {
        val res = get("/api/v1/campaigns/not-a-uuid")

        assertEquals(400, res.statusCode())
    }
}
