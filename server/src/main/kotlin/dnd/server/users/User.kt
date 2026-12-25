package dnd.server.users

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/**
 * A user account. The table is defined by Flyway (db/migration/V1__create_users.sql);
 * the column constraints here mirror it and are checked at startup.
 *
 * Not a data class: JPA entities need identity-based equality and must not
 * expose every field (e.g. passwordHash) through toString.
 */
@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, length = 50)
    var username: String,

    @Column(nullable = false, length = 254)
    var email: String,

    /** A password hash (e.g. bcrypt/argon2), never the password itself. */
    @Column(name = "password_hash", nullable = false)
    var passwordHash: String,

    /** Null until the user first logs in. */
    @Column(name = "last_login_at")
    var lastLoginAt: Instant? = null,
) {
    /** Generated on first save; null for a user that hasn't been persisted yet. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    override fun equals(other: Any?): Boolean =
        this === other || (other is User && id != null && id == other.id)

    override fun hashCode(): Int = User::class.hashCode()

    override fun toString(): String = "User(id=$id, username=$username)"
}
