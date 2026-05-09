package br.pucpr.authserver.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

@Configuration
@EnableWebSecurity
class SecurityConfiguration(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
) {
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.csrf { it.disable() }
        http.sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)
        http.exceptionHandling {
            it.authenticationEntryPoint { _, res, _ ->
                res.status = 401
                res.contentType = "application/json"
                res.writer.write("{\"message\":\"Unauthorized\"}")
            }
        }
        http.authorizeHttpRequests { auth ->
            auth.requestMatchers(HttpMethod.GET, "/**").permitAll()
            auth.requestMatchers(HttpMethod.HEAD, "/**").permitAll()
            auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
            auth.requestMatchers(HttpMethod.DELETE, "/**").authenticated()
            auth.anyRequest().permitAll()
        }
        return http.build()
    }
}
