package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.recording.model.entity.RecordingEntity
import java.time.Instant

data class RecordingDto(
    @JsonProperty("recordingId") val recordingId: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("thumbnailUrl") val thumbnailUrl: String?,
    @JsonProperty("videoTimestamp") val videoTimestamp: Instant,
    @JsonProperty("projectId") val projectId: String?,
    @JsonProperty("userId") val userId: String,
    @JsonProperty("uploadStatus") val uploadStatus: RecordingEntity.UploadStatus,
)
