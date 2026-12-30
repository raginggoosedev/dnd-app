package dnd.server.campaigns

import dnd.server.auth.CurrentUser
import dnd.server.campaigns.api.CampaignResponse
import dnd.server.campaigns.api.CampaignsApi
import dnd.server.campaigns.api.CreateCampaignRequest
import dnd.server.users.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.time.ZoneOffset
import java.util.UUID

@RestController
class CampaignsController(
    private val campaigns: CampaignRepository,
    private val users: UserRepository,
    private val currentUser: CurrentUser,
) : CampaignsApi {
    override fun createCampaign(createCampaignRequest: CreateCampaignRequest): CampaignResponse {
        val owner =
            users.findByIdOrNull(currentUser.requireId())
                ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown user")
        val campaign =
            Campaign(
                owner = owner,
                name = createCampaignRequest.name,
                description = createCampaignRequest.description,
            )
        return campaigns.save(campaign).toResponse()
    }

    override fun deleteCampaignById(id: UUID) {
        val owner = users.findByIdOrNull(currentUser.requireId()) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown user")

        val campaign = campaigns.findByIdOrNull(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "No campaign with ID $id")

        if (owner != campaign.owner) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "The authenticated user doesn't own the campaign")
        }

        campaigns.deleteById(id)
    }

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
