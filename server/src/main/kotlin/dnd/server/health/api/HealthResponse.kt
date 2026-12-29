// Generated from api/openapi.yaml by `mise run generate:server`. Do not edit.
package dnd.server.health.api

import java.util.Objects
import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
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
 * The server's status and current time.
 * @param status Always `ok` when the server can respond.
 * @param time Server time when the response was generated (ISO 8601).
 */
data class HealthResponse(

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("status", required = true)
    @get:JsonProperty("status", required = true) val status: HealthResponse.Status,

    @field:JsonInclude(JsonInclude.Include.ALWAYS)
    @param:JsonProperty("time", required = true)
    @get:JsonProperty("time", required = true) val time: java.time.OffsetDateTime
) {

    /**
    * Always `ok` when the server can respond.
    * Values: OK
    */
    enum class Status(@get:JsonValue val value: kotlin.String) {

        OK("ok");
    
        companion object {
            @JvmStatic
            @JsonCreator
            fun forValue(value: kotlin.String): Status {
                return entries.firstOrNull{ it.value == value }
                    ?: throw IllegalArgumentException("Unexpected value '$value' for enum 'Status'")
            }
        }
    }

}

