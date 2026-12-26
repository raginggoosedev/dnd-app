// Generated from api/openapi.yaml by `mise run generate:server`. Do not edit.
package dnd.server.campaigns.api

import java.util.Objects
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import jakarta.validation.Valid

/**
 * A game/campaign.
 * @param id The campaign's ID.
 * @param name The campaign's name.
 * @param description The campaign's description.
 * @param createdAt When the campaign was created.
 * @param updatedAt When the campaign was last changed.
 */
data class CampaignResponse(

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("id", required = true)
    @get:JsonProperty("id", required = true) val id: java.util.UUID,

    @get:Size(max=100)
    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("name", required = true)
    @get:JsonProperty("name", required = true) val name: kotlin.String,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("description", required = true)
    @get:JsonProperty("description", required = true) val description: kotlin.String,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("createdAt", required = true)
    @get:JsonProperty("createdAt", required = true) val createdAt: java.time.OffsetDateTime,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("updatedAt", required = true)
    @get:JsonProperty("updatedAt", required = true) val updatedAt: java.time.OffsetDateTime
) {

}

