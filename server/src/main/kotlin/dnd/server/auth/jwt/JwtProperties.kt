package dnd.server.auth.jwt

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * Non-sensitive configuration governing access token issuance and validation.
 */
@ConfigurationProperties("app.auth.jwt")
class JwtProperties(
    val issuer: String,
    val audience: String,
    val accessTokenTtl: Duration,
) {
    init {
        require(issuer.isNotBlank()) {
            "JWT issuer must not be blank"
        }

        require(audience.isNotBlank()) {
            "JWT audience must not be blank"
        }

        require(
            accessTokenTtl >= Duration.ofSeconds(1) &&
                accessTokenTtl <= Duration.ofMinutes(15) &&
                accessTokenTtl.nano == 0,
        ) {
            "JWT lifetime must be between 1 second and 15 minutes, in whole seconds"
        }
    }
}
