package com.openearable.api.factories

import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.RefreshTokenRequest
import com.openearable.api.auth.model.http.SignUpRequest
import java.util.*

object AuthFactory {
    fun createSignupRequest(emailAddress: String = generateEmail()): SignUpRequest =
        SignUpRequest(
            name = faker.name.firstName(),
            emailAddress = emailAddress,
            password = "StrongPassword123!",
        )

    fun createAuthenticationRequest(
        emailAddress: String = generateEmail(),
        password: String = "StrongPassword123!",
    ) = AuthenticationRequest(emailAddress = emailAddress, password = password)

    fun createRefreshTokenRequest(token: String) = RefreshTokenRequest(refreshToken = token)

    fun generateEmail() = "test.${UUID.randomUUID()}@example.com"
}
