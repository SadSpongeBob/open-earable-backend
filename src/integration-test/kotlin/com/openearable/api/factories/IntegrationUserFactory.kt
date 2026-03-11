package com.openearable.api.factories

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.user.model.entity.UserEntity
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
class IntegrationUserFactory(private val encoder: PasswordEncoder) {
    fun createUserEntity(
        userId: String = IdGenerator.generateId("usr"),
        emailAddress: String = AuthFactory.generateEmail(),
        password: String = "StrongPassword123!",
        pictureKey: String? = null,
    ) =
        UserEntity(
            userId = userId,
            name = faker.name.firstName().trim(),
            emailAddress = emailAddress.trim().lowercase(),
            password = encoder.encode(password.trim()),
            pictureKey = pictureKey,
        )
}
