// Generated from api/openapi.yaml by `mise run generate:server`. Do not edit.
package dnd.server.auth.api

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
 * A newly-issued access token.
 * @param accessToken A short-lived JWT access token, for the Authorization header.
 * @param expiresIn Seconds until the access token expires.
 */
data class RefreshTokenResponse(

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("accessToken", required = true)
    @get:JsonProperty("accessToken", required = true) val accessToken: kotlin.String,

    @get:Min(value=1)
    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("expiresIn", required = true)
    @get:JsonProperty("expiresIn", required = true) val expiresIn: kotlin.Int
) {

}

