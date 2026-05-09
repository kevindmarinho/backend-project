package br.pucpr.authserver.security

import br.pucpr.authserver.exceptions.UnauthorizedException
import br.pucpr.authserver.users.User
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.jackson.io.JacksonSerializer
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Component
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Date

@Component
class Jwt {
    fun parseUserToken(authorizationHeader: String): UserToken {
        val token = authorizationHeader.trim().let { h ->
            if (h.startsWith("Bearer ", ignoreCase = true)) h.substring(7).trim() else h
        }
        if (token.isEmpty()) throw UnauthorizedException("Missing bearer token")
        try {
            val claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.toByteArray()))
                .build()
                .parseSignedClaims(token)
                .payload
            val raw = claims[USER_FIELD]
                ?: throw UnauthorizedException("Invalid token: missing user claim")
            @Suppress("UNCHECKED_CAST")
            val map = raw as? Map<String, Any?>
                ?: throw UnauthorizedException("Invalid token: malformed user claim")
            val id = (map["id"] as? Number)?.toLong()
                ?: throw UnauthorizedException("Invalid token: missing user id")
            val name = map["name"] as? String ?: ""
            @Suppress("UNCHECKED_CAST")
            val roles = (map["roles"] as? Collection<*>)?.map { it.toString() }?.toSortedSet() ?: sortedSetOf()
            return UserToken(id = id, name = name, roles = roles)
        } catch (_: ExpiredJwtException) {
            throw UnauthorizedException("Token expired")
        } catch (_: JwtException) {
            throw UnauthorizedException("Invalid token")
        }
    }

    fun createToken(user: User) =
        UserToken(user).let {
            Jwts.builder().json(JacksonSerializer())
                .signWith(Keys.hmacShaKeyFor(SECRET.toByteArray()))
                .issuedAt(utcNow().toDate())
                .expiration(
                    utcNow().plusHours(
                        if (it.isAdmin) ADMIN_EXPIRE_HOURS else EXPIRE_HOURS
                    ).toDate()
                )
                .issuer(ISSUER)
                .subject("${it.id}")
                .claim(USER_FIELD, it)
                .compact()
        }

    companion object {
        const val SECRET = "eff56a337431c19cafa596c9847859f9525dcd48"
        const val ADMIN_EXPIRE_HOURS = 1L
        const val EXPIRE_HOURS = 48L
        const val ISSUER = "AuthServer"
        const val USER_FIELD = "user"

        private fun utcNow() = ZonedDateTime.now(ZoneOffset.UTC)
        private fun ZonedDateTime.toDate(): Date = Date.from(this.toInstant())
    }
}