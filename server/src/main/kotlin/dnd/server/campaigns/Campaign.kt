package dnd.server.campaigns

import dnd.server.users.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/**
 * A campaign, owned by a user. The column constraints here must mirror the
 * campaigns table's migration; they are checked at startup.
 */
@Entity
@Table(name = "campaigns")
class Campaign(
    /**
     * The user who owns the campaign. Null if that user was deleted: the campaign is
     * kept, with no owner.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    var owner: User?,

    @Column(nullable = false, length = 100)
    var name: String,

    @Column(nullable = false, columnDefinition = "text")
    var description: String,
) {
    /** Generated on first save; null for a campaign that hasn't been persisted yet. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = createdAt
        protected set

    /** Called by JPA before an existing campaign is written back to the database. */
    @PreUpdate
    protected fun touchUpdatedAt() {
        updatedAt = Instant.now()
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is Campaign && id != null && id == other.id)

    override fun hashCode(): Int = Campaign::class.hashCode()

    override fun toString(): String = "Campaign(id=$id, name=$name)"
}
