package br.pucpr.authserver.security

import br.pucpr.authserver.exceptions.UnauthorizedException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpMethod
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthenticationFilter(
    private val jwt: Jwt,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        if (HttpMethod.DELETE.matches(request.method)) {
            val header = request.getHeader("Authorization")
            if (!header.isNullOrBlank() && header.startsWith("Bearer ", ignoreCase = true)) {
                try {
                    val userToken = jwt.parseUserToken(header)
                    val auth = UsernamePasswordAuthenticationToken(
                        userToken,
                        null,
                        listOf(SimpleGrantedAuthority("ROLE_USER")),
                    )
                    auth.details = WebAuthenticationDetailsSource().buildDetails(request)
                    SecurityContextHolder.getContext().authentication = auth
                } catch (e: UnauthorizedException) {
                    response.status = HttpServletResponse.SC_UNAUTHORIZED
                    response.contentType = "application/json"
                    response.writer.write("{\"message\":\"${e.message?.replace("\"", "'")}\"}")
                    return
                }
            }
        }
        filterChain.doFilter(request, response)
    }
}
