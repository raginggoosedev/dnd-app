package dnd.server.auth

import dnd.server.auth.api.AuthApi
import dnd.server.auth.api.RefreshTokenResponse
import dnd.server.auth.jwt.JwtTokenService
import dnd.server.auth.refresh.RefreshTokenService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.time.Duration

@RestController
class AuthController(
    private val refreshTokens: RefreshTokenService,
    private val accessTokens: JwtTokenService,
) : AuthApi {
    override fun refreshAccessToken(refreshToken: String?): RefreshTokenResponse {
        val sessionToken =
            refreshTokens.findValid(refreshToken)
                ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token")
        // Reading the lazy user's id doesn't load the user, so this works outside findValid's transaction.
        val accessToken = accessTokens.issue(checkNotNull(sessionToken.user.id))
        val lifetime = Duration.between(checkNotNull(accessToken.issuedAt), checkNotNull(accessToken.expiresAt))
        return RefreshTokenResponse(
            accessToken = accessToken.tokenValue,
            expiresIn = Math.toIntExact(lifetime.seconds),
        )
    }
}
