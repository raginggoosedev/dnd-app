package dnd.server.auth.jwt

import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwtException
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JwtTokenServiceTest {
    private val now = Instant.parse("2026-01-01T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val properties =
        JwtProperties(
            issuer = "test-issuer",
            audience = "test-api",
            accessTokenTtl = Duration.ofMinutes(5),
        )

    private val configuration = JwtConfiguration()
    private val key = configuration.jwtSigningKey(randomSecret())
    private val encoder = configuration.jwtEncoder(key)
    private val decoder = configuration.jwtDecoder(key, properties, clock)
    private val service = JwtTokenService(encoder, properties, clock)

    @Test
    fun `issued token contains the required claims`() {
        val userId = UUID.randomUUID()

        val token = service.issue(userId)
        val decoded = decoder.decode(token.tokenValue)

        assertEquals(userId.toString(), decoded.subject)
        assertEquals(now, decoded.issuedAt)
        assertEquals(now.plusSeconds(300), decoded.expiresAt)
        assertEquals(properties.issuer, decoded.claims["iss"])
        assertEquals(listOf(properties.audience), decoded.audience)
        assertEquals("HS256", decoded.headers["alg"])

        assertEquals(
            setOf("sub", "iat", "exp", "iss", "aud"),
            decoded.claims.keys,
        )
    }

    @Test
    fun `expired token is rejected`() {
        val token = service.issue(UUID.randomUUID())

        val laterClock = Clock.offset(clock, Duration.ofMinutes(5))
        val laterDecoder = configuration.jwtDecoder(key, properties, laterClock)

        assertFailsWith<JwtException> {
            laterDecoder.decode(token.tokenValue)
        }
    }

    @Test
    fun `incorrectly signed token is rejected`() {
        val otherKey = configuration.jwtSigningKey(randomSecret())
        val otherEncoder = configuration.jwtEncoder(otherKey)
        val otherService = JwtTokenService(otherEncoder, properties, clock)

        val token = otherService.issue(UUID.randomUUID())

        assertFailsWith<JwtException> {
            decoder.decode(token.tokenValue)
        }
    }

    @Test
    fun `modified token is rejected`() {
        val token = service.issue(UUID.randomUUID())
        val parts = token.tokenValue.split(".")
        val signature = parts[2]
        val replacement = if (signature.first() == 'A') 'B' else 'A'

        val modified =
            "${parts[0]}.${parts[1]}.$replacement${signature.drop(1)}"

        assertFailsWith<JwtException> {
            decoder.decode(modified)
        }
    }

    @Test
    fun `malformed token is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode("invalid-token")
        }
    }

    @Test
    fun `incorrect issuer is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode(signToken(issuer = "unexpected-issuer"))
        }
    }

    @Test
    fun `incorrect audience is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode(signToken(audience = "unexpected-api"))
        }
    }

    @Test
    fun `invalid user UUID is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode(signToken(subject = "not-a-uuid"))
        }
    }

    @Test
    fun `missing issuance time is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode(
                signToken(
                    issued = null,
                    expires = now.plusSeconds(1),
                ),
            )
        }
    }

    @Test
    fun `missing expiration time is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode(signToken(expires = null))
        }
    }

    @Test
    fun `future issuance time is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode(signToken(issued = now.plusSeconds(30)))
        }
    }

    @Test
    fun `excessive token lifetime is rejected`() {
        assertFailsWith<JwtException> {
            decoder.decode(signToken(expires = now.plusSeconds(600)))
        }
    }

    @Test
    fun `empty signing secret is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            configuration.jwtSigningKey("")
        }
    }

    @Test
    fun `malformed signing secret is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            configuration.jwtSigningKey("invalid!")
        }
    }

    @Test
    fun `short signing secret is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            configuration.jwtSigningKey(randomSecret(16))
        }
    }

    private fun signToken(
        subject: String = UUID.randomUUID().toString(),
        issuer: String = properties.issuer,
        audience: String = properties.audience,
        issued: Instant? = now,
        expires: Instant? = now.plusSeconds(300),
    ): String {
        val claims =
            JwtClaimsSet
                .builder()
                .subject(subject)
                .issuer(issuer)
                .audience(listOf(audience))
                .apply {
                    issued?.let { issuedAt(it) }
                    expires?.let { expiresAt(it) }
                }.build()

        val header =
            JwsHeader
                .with(MacAlgorithm.HS256)
                .type("JWT")
                .build()

        return encoder
            .encode(JwtEncoderParameters.from(header, claims))
            .tokenValue
    }

    private fun randomSecret(size: Int = 32): String {
        val bytes = ByteArray(size)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }
}
