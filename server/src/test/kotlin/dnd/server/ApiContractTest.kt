package dnd.server

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.util.ClassUtils
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import tools.jackson.databind.JsonNode
import tools.jackson.dataformat.yaml.YAMLMapper
import java.io.File
import kotlin.test.fail

/**
 * Checks the running app against api/openapi.yaml:
 *
 * 1. Every operation in the contract is a registered route, and every registered
 *    route is in the contract (except [NOT_IN_CONTRACT]).
 * 2. Every registered route is implemented by overriding a method of a generated
 *    interface (a `dnd.server.<feature>.api` package), so controllers can't declare
 *    routes of their own or skip the generated types.
 *
 * Together these also catch generated interfaces that nothing implements: their
 * routes aren't registered, so check 1 fails.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class ApiContractTest(
    @param:Autowired @param:Qualifier("requestMappingHandlerMapping")
    private val handlerMapping: RequestMappingHandlerMapping,
) {
    private data class Route(
        val method: String,
        val path: String,
    ) {
        override fun toString() = "$method $path"
    }

    private companion object {
        /**
         * Registered routes that are deliberately not part of the contract.
         * GET / and other client routes don't appear here at all: WebConfig serves
         * them as static resources, not as controller routes.
         */
        val NOT_IN_CONTRACT =
            mapOf(
                "/error" to "Spring Boot's error controller, used to render error responses",
            )

        /** Packages the API generator writes interfaces into. */
        val GENERATED_API_PACKAGE = Regex("""dnd\.server\.[a-z][a-z0-9]*\.api""")

        val HTTP_METHODS = setOf("get", "put", "post", "delete", "options", "head", "patch", "trace")
    }

    /** Operations declared in the contract. */
    private val contractRoutes: Set<Route> by lazy {
        val spec = File(System.getProperty("api.spec") ?: error("api.spec system property not set (run via Gradle)"))
        val paths: JsonNode = YAMLMapper().readTree(spec).path("paths")
        paths
            .propertyNames()
            .flatMap { path ->
                paths
                    .path(path)
                    .propertyNames()
                    .filter { it in HTTP_METHODS }
                    .map { Route(it.uppercase(), path) }
            }.toSet()
    }

    /** Routes registered by controllers, with the method that handles each. */
    private val registeredRoutes: Map<Route, HandlerMethod> by lazy {
        handlerMapping.handlerMethods
            .flatMap { (info, handler) ->
                val methods =
                    info.methodsCondition.methods
                        .map { it.name }
                        .ifEmpty { listOf("ANY") }
                info.patternValues
                    .filterNot { it in NOT_IN_CONTRACT }
                    .flatMap { path -> methods.map { Route(it, path) to handler } }
            }.toMap()
    }

    @Test
    fun `registered routes match the contract`() {
        val missing = contractRoutes - registeredRoutes.keys
        val undocumented = registeredRoutes.keys - contractRoutes
        if (missing.isEmpty() && undocumented.isEmpty()) return
        fail(
            buildString {
                appendLine("Registered routes don't match api/openapi.yaml.")
                if (missing.isNotEmpty()) {
                    appendLine("In the contract but not implemented:")
                    missing.sortedBy { it.toString() }.forEach { appendLine("  $it") }
                }
                if (undocumented.isNotEmpty()) {
                    appendLine("Implemented but not in the contract:")
                    undocumented.sortedBy { it.toString() }.forEach { appendLine("  $it  (${registeredRoutes.getValue(it).label})") }
                }
            },
        )
    }

    @Test
    fun `every route implements a generated API interface`() {
        val violations =
            registeredRoutes
                .filterValues { generatedInterfaceDeclaring(it) == null }
                .entries
                .sortedBy { it.key.toString() }
        if (violations.isEmpty()) return
        fail(
            buildString {
                appendLine("These routes aren't implemented through a generated API interface (dnd.server.<feature>.api).")
                appendLine("Controllers must implement the generated interface and declare no routes of their own:")
                violations.forEach { (route, handler) -> appendLine("  $route  (${handler.label})") }
            },
        )
    }

    private val HandlerMethod.label get() = "${beanType.simpleName}.${method.name}()"

    /** The generated interface that declares [handler]'s method, if any. */
    private fun generatedInterfaceDeclaring(handler: HandlerMethod): Class<*>? {
        val method = handler.method
        return ClassUtils
            .getAllInterfacesForClass(handler.beanType)
            .filter { GENERATED_API_PACKAGE.matches(it.packageName) }
            .firstOrNull { iface ->
                runCatching { iface.getMethod(method.name, *method.parameterTypes) }.isSuccess
            }
    }

    @Test
    fun `API operations use the versioned protected namespace`() {
        val versionedPath = Regex("""^/api/v[1-9][0-9]*/.+$""")

        val violations =
            contractRoutes.filterNot {
                versionedPath.matches(it.path) ||
                    (it.path == "/health" && it.method == "GET")
            }

        if (violations.isNotEmpty()) {
            fail(
                "API operations outside the versioned protected namespace: " +
                    violations.joinToString(),
            )
        }
    }
}
