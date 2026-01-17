package com.openearable.api.user.model.http

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.recording.model.entity.RecordingEntity
import jakarta.validation.constraints.AssertTrue

data class UploadPhotoRequest(
    @JsonProperty("contentType") val contentType: RecordingEntity.ContentType
) {
    @JsonIgnore
    @AssertTrue(message = "Content type must be either PNG or JPEG")
    fun isValid(): Boolean =
        RecordingEntity.ContentType.PNG == contentType ||
            RecordingEntity.ContentType.JPEG == contentType
}
