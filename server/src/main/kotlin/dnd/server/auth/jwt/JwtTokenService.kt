package dnd.server.auth.jwt

import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Issues signed access tokens for authenticated user identities.
 *
 * Callers must verify the user's credentials or refresh session
 * before requesting a token.
 */
@Service
class JwtTokenService(
    private val encoder: JwtEncoder,
    private val properties: JwtProperties,
    private val clock: Clock,
) {
    fun issue(userId: UUID): Jwt {
        val issuedAt =
            clock.instant().truncatedTo(ChronoUnit.SECONDS)

        val claims =
            JwtClaimsSet
                .builder()
                .subject(userId.toString())
                .issuer(properties.issuer)
                .audience(listOf(properties.audience))
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(properties.accessTokenTtl))
                .build()

        val header =
            JwsHeader
                .with(MacAlgorithm.HS256)
                .type("JWT")
                .build()

        return encoder.encode(
            JwtEncoderParameters.from(header, claims),
        )
    }
}
