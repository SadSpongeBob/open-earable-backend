package com.openearable.api.factories

import com.openearable.api.auth.model.http.SignUpRequest
import java.util.*

object AuthFactory {
    fun createSignupRequest(): SignUpRequest =
        SignUpRequest(
            name = faker.name.firstName(),
            emailAddress = "test.${UUID.randomUUID()}@example.com",
            password = "StrongPassword123!",
        )
}
