package dnd.server.docs

import dnd.server.TestcontainersConfiguration
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Real HTTP requests against the running server; doesn't follow redirects. */
abstract class HttpTest {
    @LocalServerPort
    private var port: Int = 0

    private val http = HttpClient.newHttpClient()

    protected fun get(path: String): HttpResponse<String> =
        http.send(
            HttpRequest.newBuilder(URI.create("http://localhost:$port$path")).GET().build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    protected val HttpResponse<*>.contentType: String
        get() = headers().firstValue("Content-Type").orElse("")
}

/** DEBUG=true: Swagger UI and the contract are served at /docs (see DocsConfig). */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = ["app.debug=true"])
class DocsEnabledTest(
    @param:Autowired @param:Qualifier("requestMappingHandlerMapping")
    private val handlerMapping: RequestMappingHandlerMapping,
) : HttpTest() {
    @Test
    fun `docs redirects to docs with a trailing slash`() {
        val res = get("/docs")
        assertEquals(302, res.statusCode())
        assertTrue(
            res
                .headers()
                .firstValue("Location")
                .orElse("")
                .endsWith("/docs/"),
        )
    }

    @Test
    fun `docs serves the Swagger UI page`() {
        val res = get("/docs/")
        assertEquals(200, res.statusCode())
        assertContains(res.contentType, "text/html")
        assertContains(res.body(), "swagger-ui-bundle.js")
        assertContains(res.body(), "openapi.yaml")
    }

    @Test
    fun `the served spec is api openapi yaml`() {
        val spec = File(System.getProperty("api.spec") ?: error("api.spec system property not set (run via Gradle)"))
        val res = get("/docs/openapi.yaml")
        assertEquals(200, res.statusCode())
        assertContains(res.contentType, "application/yaml")
        assertEquals(spec.readText(), res.body())
    }

    @Test
    fun `Swagger UI assets are served without a version in the path`() {
        val js = get("/webjars/swagger-ui/swagger-ui-bundle.js")
        assertEquals(200, js.statusCode())
        assertContains(js.contentType, "javascript")
        val css = get("/webjars/swagger-ui/swagger-ui.css")
        assertEquals(200, css.statusCode())
        assertContains(css.contentType, "text/css")
    }

    @Test
    fun `docs aren't controller routes, so they stay out of the API contract`() {
        val paths = handlerMapping.handlerMethods.keys.flatMap { it.patternValues }
        assertTrue(paths.none { it.startsWith("/docs") || it.startsWith("/webjars") }, "unexpected routes: $paths")
    }
}

/** DEBUG=false (production): nothing under /docs or /webjars is served. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = ["app.debug=false"])
class DocsDisabledTest : HttpTest() {
    @Test
    fun `the spec isn't served`() {
        assertEquals(404, get("/docs/openapi.yaml").statusCode())
    }

    @Test
    fun `Swagger UI assets aren't served`() {
        assertEquals(404, get("/webjars/swagger-ui/swagger-ui-bundle.js").statusCode())
    }

    @Test
    fun `docs falls through to the client app`() {
        val res = get("/docs")
        assertEquals(200, res.statusCode())
        // The stand-in client bundle from src/test/resources/static.
        assertContains(res.body(), "test bundle")
    }
}
