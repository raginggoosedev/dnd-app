package dnd.server

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.Resource
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.resource.PathResourceResolver

/**
 * Serves the client bundle and lets a separately hosted client call the API.
 *
 * Controllers always win over static files, so API routes need no exclusion
 * list. Any other path is looked up in classpath:/static (client/dist, copied
 * in at build time). Real files are served as-is; extension-less paths that
 * are not files ("/", "/campaigns/42") get index.html so the client router can
 * handle them; missing files with an extension ("/nope.js") are a 404.
 * Without a bundle (API-only build) every non-API path is a 404.
 */
@Configuration
class WebConfig(
    @param:Value("\${app.cors.allowed-origins:}") private val allowedOrigins: List<String>,
) : WebMvcConfigurer {
    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        registry
            .addResourceHandler("/**")
            .addResourceLocations("classpath:/static/")
            .resourceChain(true)
            .addResolver(SpaFallbackResolver())
    }

    /** Only needed when the client is served from a different origin than the server. */
    override fun addCorsMappings(registry: CorsRegistry) {
        val origins = allowedOrigins.map { it.trim() }.filter { it.isNotEmpty() }
        if (origins.isEmpty()) return
        registry
            .addMapping("/**")
            .allowedOrigins(*origins.toTypedArray())
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
    }
}

private class SpaFallbackResolver : PathResourceResolver() {
    override fun getResource(
        resourcePath: String,
        location: Resource,
    ): Resource? {
        super.getResource(resourcePath, location)?.let { return it }
        if (resourcePath.substringAfterLast('/').contains('.')) return null
        return super.getResource("index.html", location)
    }
}
