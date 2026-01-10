package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty

data class DuplicateRecordingRequest(
    @JsonProperty("recordingIds") @field:NotEmpty val recordingIds: List<@NotBlank String>,
    @JsonProperty("projectId") val projectId: String? = null,
)
