package dnd.server.auth

import dnd.server.users.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.security.MessageDigest
import java.time.Instant
import java.util.HexFormat
import java.util.UUID

/**
 * A refresh token issued to a user. Only a hash of the token is stored, never the
 * token itself. The column constraints here must mirror the refresh_tokens table's
 * migration; they are checked at startup.
 */
@Entity
@Table(
    name = "refresh_tokens",
    indexes = [Index(name = "refresh_tokens_user_id_idx", columnList = "user_id")],
)
class RefreshToken(
    /** The user the token was issued to. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User,
    @Column(name = "token_hash", nullable = false)
    var tokenHash: String,
    @Column(name = "expires_at", nullable = false)
    var expiresAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    override fun equals(other: Any?): Boolean = this === other || (other is RefreshToken && id != null && id == other.id)

    override fun hashCode(): Int = RefreshToken::class.hashCode()

    // Leaves out tokenHash, like User leaves out passwordHash.
    override fun toString(): String = "RefreshToken(id=$id, expiresAt=$expiresAt)"

    companion object {
        // Static method to get the SHA-256 hash for any raw string
        fun hash(rawToken: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(rawToken.toByteArray())
            return HexFormat.of().formatHex(digest)
        }
    }
}
