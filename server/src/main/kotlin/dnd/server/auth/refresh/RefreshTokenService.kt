package dnd.server.auth.refresh

import dnd.server.users.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.util.Base64
import java.util.HexFormat
import java.util.UUID

/**
 * Issues and verifies refresh tokens. Only a hash of each token is stored; the raw
 * token exists only in the user's cookie.
 */
@Service
class RefreshTokenService(
    private val refreshTokens: RefreshTokenRepository,
    private val users: UserRepository,
    private val clock: Clock,
) {
    /**
     * Mints a refresh token for [userId], stores its hash, and returns the raw token
     * (for the cookie). Fails if no user has that ID.
     */
    @Transactional
    fun issue(userId: UUID): String {
        val raw = newRawToken()
        val expiresAt = clock.instant().plus(TTL)
        refreshTokens.save(RefreshToken(user = users.getReferenceById(userId), tokenHash = hash(raw), expiresAt = expiresAt))
        return raw
    }

    /** The token [rawToken] refers to, or null if it's missing, unknown or expired. */
    @Transactional(readOnly = true)
    fun findValid(rawToken: String?): RefreshToken? {
        if (rawToken.isNullOrBlank()) return null
        val token = refreshTokens.findByTokenHash(hash(rawToken)) ?: return null
        return token.takeIf { it.expiresAt.isAfter(clock.instant()) }
    }

    /** How tokens are stored and looked up: the lowercase hex SHA-256 of the raw token. */
    internal fun hash(rawToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(rawToken.toByteArray())
        return HexFormat.of().formatHex(digest)
    }

    private fun newRawToken(): String {
        val bytes = ByteArray(TOKEN_BYTES).also { random.nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /** Configurable properties */
    companion object {
        /** How long a refresh token stays valid */
        val TTL: Duration = Duration.ofDays(7)

        private const val TOKEN_BYTES = 32
        private val random = SecureRandom()
    }
}
