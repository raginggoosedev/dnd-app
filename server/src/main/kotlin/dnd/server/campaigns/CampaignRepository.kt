package dnd.server.campaigns

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CampaignRepository : JpaRepository<Campaign, UUID>
