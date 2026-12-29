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
 * Starts a throwaway PostgreSQL in Docker for tests that load the full app,
 * and points the datasource at it (@ServiceConnection). Flyway migrates it on
 * startup, so these tests also verify the migrations match the entities.
 */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {
    @Bean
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
}
