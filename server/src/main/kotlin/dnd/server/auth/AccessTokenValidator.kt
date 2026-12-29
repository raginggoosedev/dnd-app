package dnd.server.auth

import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.Jwt
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Enforces the application's access token claim requirements.
 *
 * Signature verification and standard timestamp validation are
 * performed separately by Spring Security.
 */
class AccessTokenValidator(
    private val properties: JwtProperties,
    private val clock: Clock,
) : OAuth2TokenValidator<Jwt> {
    override fun validate(token: Jwt): OAuth2TokenValidatorResult {
        val subject = token.claims["sub"] as? String
        val audience = token.claims["aud"] as? Collection<*>
        val issuedAt = token.claims["iat"] as? Instant
        val expiresAt = token.claims["exp"] as? Instant
        val now = clock.instant()

        if (token.headers["typ"] != "JWT") {
            return invalid("Invalid token type")
        }

        if (token.claims["iss"] != properties.issuer) {
            return invalid("Invalid token issuer")
        }

        if (audience?.contains(properties.audience) != true) {
            return invalid("Invalid token audience")
        }

        if (subject == null || !isCanonicalUuid(subject)) {
            return invalid("Invalid token subject")
        }

        if (issuedAt == null || expiresAt == null) {
            return invalid("Missing token timestamps")
        }

        if (issuedAt.isAfter(now)) {
            return invalid("Invalid token issuance time")
        }

        if (!expiresAt.isAfter(now) || !expiresAt.isAfter(issuedAt)) {
            return invalid("Invalid token expiration time")
        }

        if (Duration.between(issuedAt, expiresAt) > properties.accessTokenTtl) {
            return invalid("Invalid token lifetime")
        }

        return OAuth2TokenValidatorResult.success()
    }

    private fun isCanonicalUuid(value: String): Boolean =
        try {
            UUID.fromString(value).toString() == value
        } catch (_: IllegalArgumentException) {
            false
        }

    private fun invalid(description: String): OAuth2TokenValidatorResult =
        OAuth2TokenValidatorResult.failure(
            OAuth2Error("invalid_token", description, null),
        )
}
