package com.openearable.api.common.factory

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.user.model.entity.UserEntity
import java.util.*

object UserFactory {
    fun createUserEntity(
        name: String = faker.name.firstName(),
        userId: String = IdGenerator.generateId("usr"),
        emailAddress: String = "test.${UUID.randomUUID()}@example.com",
        password: String = "StrongPassword123!",
        pictureKey: String? = null,
    ) =
        UserEntity(
            name = name.trim(),
            emailAddress = emailAddress.trim().lowercase(),
            password = password.trim(),
            pictureKey = null,
        )
}
