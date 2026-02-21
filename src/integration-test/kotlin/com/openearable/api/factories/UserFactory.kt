package com.openearable.api.factories

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.user.model.entity.UserEntity
import java.util.*
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
class UserFactory(private val encoder: PasswordEncoder) {
    fun createUserEntity(
        userId: String = IdGenerator.generateId("usr"),
        emailAddress: String = "test.${UUID.randomUUID()}@example.com",
        password: String = "StrongPassword123!",
        pictureKey: String? = null,
    ) =
        UserEntity(
            name = faker.name.firstName().trim(),
            emailAddress = emailAddress.trim().lowercase(),
            password = encoder.encode(password.trim()),
            pictureKey = null,
        )
}
