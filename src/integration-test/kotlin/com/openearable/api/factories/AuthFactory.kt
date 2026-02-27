package com.openearable.api.factories

import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.RefreshTokenRequest
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.auth.model.http.UpdateProfileRequest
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

    fun createRefreshTokenRequest(token: String) = RefreshTokenRequest(refreshToken = token)

    fun createUpdateProfileRequest(
        name: String = faker.name.firstName(),
        emailAddress: String = generateEmail(),
        password: String = "ChangedPassword123!",
    ) = UpdateProfileRequest(name = name, emailAddress = emailAddress, password = password)

    fun generateEmail() = "test.${UUID.randomUUID()}@example.com"
}
