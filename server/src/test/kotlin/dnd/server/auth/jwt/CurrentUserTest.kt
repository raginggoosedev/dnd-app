package dnd.server.auth.jwt

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CurrentUserTest {
    private val currentUser = CurrentUser()

    @AfterEach
    fun clearContext() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `authenticated identity is returned`() {
        val userId = UUID.randomUUID()
        authenticate(userId)

        assertEquals(userId, currentUser.requireId())
    }

    @Test
    fun `missing authentication is rejected`() {
        assertFailsWith<AuthenticationCredentialsNotFoundException> {
            currentUser.requireId()
        }
    }

    @Test
    fun `resource owner is authorized`() {
        val userId = UUID.randomUUID()
        authenticate(userId)

        currentUser.requireOwner(userId)
    }

    @Test
    fun `different user is denied access`() {
        val userId =
            UUID.fromString(
                "00000000-0000-4000-8000-000000000001",
            )
        val ownerId =
            UUID.fromString(
                "00000000-0000-4000-8000-000000000002",
            )

        authenticate(userId)

        assertFailsWith<AccessDeniedException> {
            currentUser.requireOwner(ownerId)
        }
    }

    private fun authenticate(userId: UUID) {
        val jwt =
            Jwt
                .withTokenValue("test-token")
                .header("alg", "HS256")
                .claim("sub", userId.toString())
                .build()

        val context = SecurityContextHolder.createEmptyContext()
        context.authentication = JwtAuthenticationToken(jwt, emptyList())

        SecurityContextHolder.setContext(context)
    }
}
