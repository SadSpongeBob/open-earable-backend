package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotEmpty

data class DuplicateRecordingRequest(
    @JsonProperty("recordingIds") @field:NotEmpty val recordingIds: List<String>,
    @JsonProperty("projectId") val projectId: String? = null,
) {
    @AssertTrue(message = "recordingIds must not contain blank values")
    fun isValid(): Boolean = recordingIds.all(String::isNotBlank)
}
