package dnd.server

import dnd.server.health.api.HealthApi
import dnd.server.health.api.HealthResponse
import org.springframework.web.bind.annotation.RestController
import java.time.OffsetDateTime

@RestController
class HealthController : HealthApi {

    override fun getHealth(): HealthResponse =
        HealthResponse(status = HealthResponse.Status.OK, time = OffsetDateTime.now())
}
