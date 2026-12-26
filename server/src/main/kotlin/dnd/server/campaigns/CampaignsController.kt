package dnd.server.campaigns

import dnd.server.campaigns.api.CampaignResponse
import dnd.server.campaigns.api.CampaignsApi
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.time.ZoneOffset
import java.util.UUID

@RestController
class CampaignsController(
    private val campaigns: CampaignRepository,
) : CampaignsApi {
    override fun getCampaignById(id: UUID): CampaignResponse =
        campaigns.findByIdOrNull(id)?.toResponse()
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "No campaign with ID $id")
}

private fun Campaign.toResponse() =
    CampaignResponse(
        id = id!!,
        name = name,
        description = description,
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
        updatedAt = updatedAt.atOffset(ZoneOffset.UTC),
    )
