package dnd.server.auth.jwt

import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import java.time.Clock
import java.time.Duration
import java.util.Base64
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Configures JWT signing and verification, including the signing key,
 * encoder, decoder and token validation policies.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties::class)
class JwtConfiguration {
    @Bean
    fun clock(): Clock = Clock.systemUTC()

    @Bean
    fun jwtSigningKey(
        @Value("\${app.auth.jwt.secret}") secret: String,
    ): SecretKey {
        val bytes =
            try {
                Base64.getDecoder().decode(secret)
            } catch (_: IllegalArgumentException) {
                throw IllegalArgumentException(
                    "JWT signing secret must be valid Base64",
                )
            }

        return try {
            require(bytes.size >= 32) {
                "JWT signing secret must contain at least 32 bytes"
            }

            SecretKeySpec(bytes, "HmacSHA256")
        } finally {
            bytes.fill(0)
        }
    }

    @Bean
    fun jwtEncoder(key: SecretKey): JwtEncoder =
        NimbusJwtEncoder
            .withSecretKey(key)
            .algorithm(MacAlgorithm.HS256)
            .build()

    @Bean
    fun jwtDecoder(
        key: SecretKey,
        properties: JwtProperties,
        clock: Clock,
    ): JwtDecoder {
        val decoder =
            NimbusJwtDecoder
                .withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build()

        val timestampValidator =
            JwtTimestampValidator(Duration.ZERO).apply {
                setClock(clock)
                setAllowEmptyExpiryClaim(false)
            }

        decoder.setJwtValidator(
            DelegatingOAuth2TokenValidator(
                timestampValidator,
                AccessTokenValidator(properties, clock),
            ),
        )

        val claimConverter =
            MappedJwtClaimSetConverter.withDefaults(emptyMap())

        decoder.setClaimSetConverter { claims ->
            // Reject a missing issuance time before default claim conversion
            // can synthesize it from the expiration timestamp.
            if (claims["iat"] == null) {
                throw BadJwtException("Missing token issuance time")
            }

            requireNotNull(claimConverter.convert(claims))
        }

        return decoder
    }
}
