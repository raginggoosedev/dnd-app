package dnd.server

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

data class HealthResponse(val status: String, val time: Instant)

@RestController
class HealthController {

    @GetMapping("/health")
    fun health(): HealthResponse = HealthResponse(status = "ok", time = Instant.now())
}
