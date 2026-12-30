package dnd.server

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.security.SecureRandom
import java.util.Base64

/**
 * Points tests that load the full app at a throwaway PostgreSQL in Docker
 * (@ServiceConnection). Flyway migrates it on startup, so these tests also
 * verify the migrations match the entities.
 *
 * One container is shared by every test class: each distinct test
 * configuration gets its own Spring context, and without sharing each context
 * would start its own database. Testcontainers removes the container when the
 * test JVM exits.
 */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {
    // destroyMethod = "": a closing Spring context must not stop the shared container.
    @Bean(destroyMethod = "")
    @ServiceConnection
    fun postgres(): PostgreSQLContainer = PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"))

    @Bean
    fun jwtTestProperties(): DynamicPropertyRegistrar {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val secret = Base64.getEncoder().encodeToString(bytes)
        bytes.fill(0)

        return DynamicPropertyRegistrar { registry ->
            registry.add("app.auth.jwt.secret") { secret }
        }
    }

    private companion object {
        val sharedPostgres: PostgreSQLContainer by lazy {
            PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine")).apply { start() }
        }
    }
}
