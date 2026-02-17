package com.openearable.api.auth.model.mapper

import com.openearable.api.auth.model.http.AuthenticationResponse
import com.openearable.api.auth.model.http.UpdateProfileRequest
import com.openearable.api.user.model.entity.UserEntity
import org.springframework.security.crypto.password.PasswordEncoder

object AuthMapper {
    /**
     * Maps authentication tokens to an AuthenticationResponse object.
     *
     * @param authToken The access token
     * @param refreshToken The refresh token
     * @return AuthenticationResponse containing both tokens
     * @author mayasjain
     */
    fun mapToAuthenticationResponse(authToken: String, refreshToken: String): AuthenticationResponse =
        AuthenticationResponse(
            accessToken = authToken,
            refreshToken = refreshToken,
        )

    /**
     * Updates a UserEntity with data from UpdateProfileRequest.
     * Handles password encoding if a new password is provided.
     *
     * @param entity The current UserEntity to update
     * @param request The UpdateProfileRequest containing new profile data
     * @param encoder The PasswordEncoder for encoding new passwords
     * @return Updated UserEntity with new values
     * @author mayasjain
     */
    fun updateUser(
        entity: UserEntity,
        request: UpdateProfileRequest,
        encoder: PasswordEncoder,
    ): UserEntity =
        entity.copy(
            name = request.name.trim(),
            emailAddress = request.emailAddress.trim().lowercase(),
            password =
                if (!request.password.isNullOrBlank()) {
                    encoder.encode(request.password.trim())
                } else {
                    entity.password
                },
        )
}
