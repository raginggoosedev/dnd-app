package dnd.server.auth.jwt

import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Provides the verified identity associated with the current request.
 */
@Component
class CurrentUser {
    /**
     * Returns the UUID of the currently authenticated user.
     *
     * @throws AuthenticationCredentialsNotFoundException if no authenticated
     * JWT identity is associated with the current request.
     */
    fun requireId(): UUID {
        val authentication =
            SecurityContextHolder.getContext().authentication
                as? JwtAuthenticationToken

        if (authentication == null || !authentication.isAuthenticated) {
            throw AuthenticationCredentialsNotFoundException(
                "Authentication required",
            )
        }

        return UUID.fromString(authentication.name)
    }

    /**
     * Requires the authenticated user to own the requested resource.
     *
     * ownerId must come from authoritative server-side data.
     */
    fun requireOwner(ownerId: UUID) {
        if (requireId() != ownerId) {
            throw AccessDeniedException("Access denied")
        }
    }
}
