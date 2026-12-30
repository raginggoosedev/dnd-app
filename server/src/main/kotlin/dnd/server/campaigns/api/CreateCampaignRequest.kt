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
 * A campaign to create.
 * @param name The campaign's name.
 * @param description The campaign's description. May be empty.
 */
data class CreateCampaignRequest(

    @get:Size(min=1,max=100)
    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("name", required = true)
    @get:JsonProperty("name", required = true) val name: kotlin.String,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("description", required = true)
    @get:JsonProperty("description", required = true) val description: kotlin.String
) {

}

