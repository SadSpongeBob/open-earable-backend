package com.openearable.api.common.factory

import com.openearable.api.auth.model.entity.RefreshTokenEntity
import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.RefreshTokenRequest
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.auth.model.http.UpdateProfileRequest
import com.openearable.api.common.model.util.IdGenerator
import java.util.*

object AuthFactory {
    fun createSignupRequest(
        name: String = faker.name.firstName(),
        emailAddress: String = generateEmail(),
        password: String = "StrongPassword123!",
    ): SignUpRequest = SignUpRequest(name = name, emailAddress = emailAddress, password = password)

    fun createAuthenticationRequest(
        emailAddress: String = generateEmail(),
        password: String = "StrongPassword123!",
    ) = AuthenticationRequest(emailAddress = emailAddress, password = password)

    fun createRefreshTokenRequest(token: String = faker.random.randomString(length = 24)) =
        RefreshTokenRequest(token)

    fun createRefreshToken(
        refreshToken: String = "mock.jwt.token",
        expiration: Long = 86400000L,
        userId: String = IdGenerator.generateId("usr"),
    ) = RefreshTokenEntity(token = refreshToken, userId = userId, expiration = expiration)

    fun generateEmail() = "test.${UUID.randomUUID()}@example.com"

    fun createUpdateProfileRequest(
        name: String = faker.name.firstName(),
        emailAddress: String = generateEmail(),
        password: String? = "ChangedPassword123!",
    ) =
        UpdateProfileRequest(
            name = name,
            emailAddress = emailAddress,
            password = password,
        )
}
