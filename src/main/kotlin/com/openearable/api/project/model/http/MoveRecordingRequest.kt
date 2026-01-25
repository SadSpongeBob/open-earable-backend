package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty

data class MoveRecordingRequest(
    @JsonProperty("recordingIds") val recordingIds: List<String>,
    @JsonProperty("targetProjectId") @field:NotBlank val targetProjectId: String,
)
