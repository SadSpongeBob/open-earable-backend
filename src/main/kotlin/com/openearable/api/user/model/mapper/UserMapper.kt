package com.openearable.api.user.model.mapper

import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.user.model.entity.UserEntity
import com.openearable.api.user.model.http.UploadPhotoResponse
import com.openearable.api.user.model.http.UserDto
import org.springframework.security.crypto.password.PasswordEncoder

object UserMapper {
    fun mapSignupRequestToUser(signUpRequest: SignUpRequest, encoder: PasswordEncoder): UserEntity =
        UserEntity(
            name = signUpRequest.name.trim(),
            emailAddress = signUpRequest.emailAddress.trim().lowercase(),
            password = encoder.encode(signUpRequest.password.trim()),
            pictureKey = null,
        )

    fun mapPutToUploadResponse(presignedPut: PresignedPut): UploadPhotoResponse =
        UploadPhotoResponse(
            key = presignedPut.key,
            uploadUrl = presignedPut.url,
            requiredHeaders = presignedPut.requiredHeaders,
        )

    fun mapEntityToDto(entity: UserEntity, photoUrl: String?): UserDto =
        UserDto(
            userId = entity.userId,
            name = entity.name,
            emailAddress = entity.emailAddress,
            photoUrl = photoUrl,
        )
}
