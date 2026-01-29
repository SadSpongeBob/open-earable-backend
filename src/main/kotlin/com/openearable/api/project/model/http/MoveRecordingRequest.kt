package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty

data class MoveRecordingRequest(
    @JsonProperty("recordingIds") val recordingIds: List<String>,
    @JsonProperty("targetProjectId") val targetProjectId: String?,
)
