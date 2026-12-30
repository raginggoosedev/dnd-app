package dnd.server.auth

import jakarta.servlet.DispatcherType
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain

/**
 * Separates protected API requests from the public client application.
 *
 * API operations must be explicitly permitted or authenticated.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(
    type = ConditionalOnWebApplication.Type.SERVLET,
)
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig {
    @Bean
    @Order(1)
    fun apiSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .securityMatcher("/api", "/api/**")
            .authorizeHttpRequests {
                // New API endpoints must declare an explicit access policy.
                it
                    .requestMatchers(HttpMethod.GET, "/api/v1/campaigns/{id}")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/campaigns")
                    .authenticated()
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/campaigns/{id}")
                    .authenticated()
                    .anyRequest()
                    .denyAll()
            }.oauth2ResourceServer {
                it.jwt(Customizer.withDefaults())
            }.sessionManagement {
                it.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            }.cors(Customizer.withDefaults())
            .csrf {
                // This chain accepts bearer authentication only.
                it.disable()
            }.requestCache {
                it.disable()
            }.formLogin {
                it.disable()
            }.httpBasic {
                it.disable()
            }.logout {
                it.disable()
            }

        return http.build()
    }

    @Bean
    @Order(2)
    fun publicSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .authorizeHttpRequests {
                it
                    .dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.HEAD, "/**")
                    .permitAll()
                    .anyRequest()
                    .denyAll()
            }.sessionManagement {
                it.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            }.cors(Customizer.withDefaults())
            .csrf {
                // No state-changing public application routes are permitted.
                it.disable()
            }.requestCache {
                it.disable()
            }.formLogin {
                it.disable()
            }.httpBasic {
                it.disable()
            }.logout {
                it.disable()
            }

        return http.build()
    }
}
