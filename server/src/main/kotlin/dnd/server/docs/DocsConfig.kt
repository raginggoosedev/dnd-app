package dnd.server.docs

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.resource.LiteWebJarsResourceResolver

/**
 * Swagger UI for the API contract, at /docs. Development only: this class
 * exists only when app.debug is true (DEBUG=true), so in production none of
 * these paths are served.
 *
 * - /docs               redirects to /docs/
 * - /docs/              the Swagger UI page (resources/docs/index.html)
 * - /docs/openapi.yaml  the contract, copied from api/openapi.yaml at build time
 * - /webjars/...        Swagger UI's scripts and styles (org.webjars:swagger-ui)
 *
 * These are redirects and static files, not controllers, so they aren't part of
 * the API contract and ApiContractTest doesn't see them. The more specific
 * patterns here take precedence over WebConfig's catch-all client fallback.
 */
@Configuration
@ConditionalOnBooleanProperty("app.debug")
class DocsConfig : WebMvcConfigurer {
    override fun addViewControllers(registry: ViewControllerRegistry) {
        registry.addRedirectViewController("/docs", "/docs/")
        registry.addViewController("/docs/").setViewName("forward:/docs/index.html")
    }

    override fun addResourceHandlers(registry: ResourceHandlerRegistry) {
        registry
            .addResourceHandler("/docs/**")
            .addResourceLocations("classpath:/docs/")
        // Spring Boot's default /webjars mapping is off (spring.web.resources.add-mappings:
        // false), so map it here. The resolver lets the page omit the version number.
        registry
            .addResourceHandler("/webjars/**")
            .addResourceLocations("classpath:/META-INF/resources/webjars/")
            .resourceChain(true)
            .addResolver(LiteWebJarsResourceResolver())
    }
}
