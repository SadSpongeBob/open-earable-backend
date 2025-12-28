package com.openearable.api.user.model.mapper

import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.user.model.entity.UserEntity
import org.springframework.security.crypto.password.PasswordEncoder

object UserMapper {
    fun mapSignupRequestToUser(signUpRequest: SignUpRequest, encoder: PasswordEncoder): UserEntity =
        UserEntity(
            name = signUpRequest.name.trim(),
            emailAddress = signUpRequest.emailAddress.trim().lowercase(),
            password = encoder.encode(signUpRequest.password.trim()),
            pictureKey = null,
        )
}
