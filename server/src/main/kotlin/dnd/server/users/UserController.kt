package dnd.server.users

import dnd.server.auth.jwt.CurrentUser
import dnd.server.users.api.CurrentUserResponse
import dnd.server.users.api.UsersApi
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.time.ZoneOffset

@RestController
class UserController(
    private val currentUser: CurrentUser,
    private val users: UserRepository,
) : UsersApi {
    override fun getCurrentUser(): CurrentUserResponse {
        val user =
            users.findByIdOrNull(currentUser.requireId())
                ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown user")
        return user.toCurrentUserResponse()
    }
}

private fun User.toCurrentUserResponse() =
    CurrentUserResponse(
        username = username,
        email = email,
        // loginAt is technically nullable since a newly-created user hasn't logged-in yet, but here it is safe to assert it is not null
        // because a user cannot have a JWT unless they have logged in at least once
        lastLoginAt = checkNotNull(lastLoginAt) { "User $id has a token but no recorded login" }.atOffset(ZoneOffset.UTC),
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
    )
