package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotEmpty

data class MoveRecordingRequest(
    @JsonProperty("recordingIds") @field:NotEmpty(message = "recordingIds cannot be empty") val recordingIds: List<String>,
    @JsonProperty("targetProjectId") @field:NotEmpty(message = "targetProjectId cannot be empty") val targetProjectId: String,
)
