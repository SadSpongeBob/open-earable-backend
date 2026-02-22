package com.openearable.api.common.factory

import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.SignUpRequest
import java.util.*

object AuthFactory {
    fun createSignupRequest(
        name: String = faker.name.firstName(),
        emailAddress: String = "test.${UUID.randomUUID()}@example.com",
        password: String = "StrongPassword123!",
    ): SignUpRequest = SignUpRequest(name = name, emailAddress = emailAddress, password = password)

    fun createAuthenticationRequest(
        emailAddress: String = "test.${UUID.randomUUID()}@example.com",
        password: String = "StrongPassword123!",
    ) = AuthenticationRequest(emailAddress = emailAddress, password = password)
}
