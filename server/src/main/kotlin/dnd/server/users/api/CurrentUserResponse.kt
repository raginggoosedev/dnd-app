// Generated from api/openapi.yaml by `mise run generate:server`. Do not edit.
package dnd.server.users.api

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
 * The account of the authenticated user.
 * @param username The user's username.
 * @param email The user's email address.
 * @param lastLoginAt When the user last logged in.
 * @param createdAt When the account was created.
 */
data class CurrentUserResponse(

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("username", required = true)
    @get:JsonProperty("username", required = true) val username: kotlin.String,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("email", required = true)
    @get:JsonProperty("email", required = true) val email: kotlin.String,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("lastLoginAt", required = true)
    @get:JsonProperty("lastLoginAt", required = true) val lastLoginAt: java.time.OffsetDateTime,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("createdAt", required = true)
    @get:JsonProperty("createdAt", required = true) val createdAt: java.time.OffsetDateTime
) {

}

