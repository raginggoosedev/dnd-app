package dnd.server.campaigns

import dnd.server.TestcontainersConfiguration
import dnd.server.auth.JwtTokenService
import dnd.server.users.User
import dnd.server.users.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.data.repository.findByIdOrNull
import org.springframework.jdbc.core.JdbcTemplate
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

/** The campaign endpoints, with real HTTP requests against the running server. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CampaignsControllerTest(
    @param:Autowired private val campaigns: CampaignRepository,
    @param:Autowired private val users: UserRepository,
    @param:Autowired private val tokens: JwtTokenService,
    @param:Autowired private val jdbc: JdbcTemplate,
) {
    @LocalServerPort
    private var port: Int = 0

    private val http = HttpClient.newHttpClient()

    private fun get(path: String): HttpResponse<String> =
        http.send(
            HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).GET().build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    private fun postCampaign(
        name: String,
        description: String,
        token: String? = null,
    ): HttpResponse<String> {
        val body = JsonMapper().writeValueAsString(mapOf("name" to name, "description" to description))
        val request =
            HttpRequest
                .newBuilder(URI.create("http://localhost:$port/api/v1/campaigns"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
        if (token != null) request.header("Authorization", "Bearer $token")
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun deleteCampaign(
        id: String,
        token: String? = null,
    ): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/api/v1/campaigns/$id")).DELETE()
        if (token != null) request.header("Authorization", "Bearer $token")
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun campaignOwnedBy(owner: User): UUID =
        campaigns.save(Campaign(owner = owner, name = "Out of the Abyss", description = "Escape from the Underdark.")).id!!

    /** Saves an ordinary user (no special roles) and returns it with an access token for it. */
    private fun userWithToken(): Pair<User, String> {
        // Usernames and emails are unique, and the database outlives a single test.
        val name = "campaign-creator-${UUID.randomUUID().toString().take(8)}"
        val user =
            users.save(
                User(username = name, email = "$name@example.test", passwordHash = "not-a-real-hash", lastLoginAt = Instant.now()),
            )
        return user to tokens.issue(user.id!!).tokenValue
    }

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
    fun `any user with a valid token can create a campaign`() {
        val (_, token) = userWithToken()

        val res = postCampaign("Tomb of Annihilation", "A death curse in Chult.", token)

        assertEquals(201, res.statusCode())
        assertContains(res.headers().firstValue("Content-Type").orElse(""), "application/json")
        val body = JsonMapper().readTree(res.body())
        assertEquals(setOf("id", "name", "description", "createdAt", "updatedAt"), body.propertyNames().toSet())
        assertEquals("Tomb of Annihilation", body["name"].asString())
        assertEquals("A death curse in Chult.", body["description"].asString())
    }

    @Test
    fun `creating a campaign requires a valid token`() {
        val before = campaigns.count()

        assertEquals(401, postCampaign("No token", "", token = null).statusCode())
        assertEquals(401, postCampaign("Bad token", "", token = "not-a-jwt").statusCode())

        assertEquals(before, campaigns.count(), "no campaign should have been created")
    }

    @Test
    fun `a created campaign is stored in the database, owned by the caller`() {
        val (user, token) = userWithToken()

        val res = postCampaign("Storm King's Thunder", "Giants are on the move.", token)

        assertEquals(201, res.statusCode())
        val id = UUID.fromString(JsonMapper().readTree(res.body())["id"].asString())
        // Read the row directly, so this checks what was written, not what the server returned.
        val row = jdbc.queryForMap("select name, description, owner_id from campaigns where id = ?", id)
        assertEquals("Storm King's Thunder", row["name"])
        assertEquals("Giants are on the move.", row["description"])
        assertEquals(user.id, row["owner_id"])
    }

    @Test
    fun `returns 400 for a malformed ID`() {
        val res = get("/api/v1/campaigns/not-a-uuid")

        assertEquals(400, res.statusCode())
    }

    @Test
    fun `the owner can delete their campaign`() {
        val (owner, token) = userWithToken()
        val id = campaignOwnedBy(owner)

        val res = deleteCampaign(id.toString(), token)

        assertEquals(204, res.statusCode())
        assertEquals("", res.body())
        assertEquals(false, campaigns.existsById(id), "the campaign should be gone from the database")
    }

    @Test
    fun `deleting a campaign requires a valid token`() {
        val (owner, _) = userWithToken()
        val id = campaignOwnedBy(owner)

        assertEquals(401, deleteCampaign(id.toString(), token = null).statusCode())
        assertEquals(401, deleteCampaign(id.toString(), token = "not-a-jwt").statusCode())

        assertEquals(true, campaigns.existsById(id), "the campaign should not have been deleted")
    }

    @Test
    fun `only the owner can delete a campaign`() {
        val (owner, _) = userWithToken()
        val (_, otherToken) = userWithToken()
        val id = campaignOwnedBy(owner)

        val res = deleteCampaign(id.toString(), otherToken)

        assertEquals(403, res.statusCode())
        assertEquals(true, campaigns.existsById(id), "the campaign should not have been deleted")
    }

    @Test
    fun `deleting a campaign that doesn't exist returns 404`() {
        val (_, token) = userWithToken()

        val res = deleteCampaign("7c9e6679-7425-40de-944b-e07fc1f90ae7", token)

        assertEquals(404, res.statusCode())
    }

    @Test
    fun `deleting with a malformed ID returns 400`() {
        val (_, token) = userWithToken()

        val res = deleteCampaign("not-a-uuid", token)

        assertEquals(400, res.statusCode())
    }
}
