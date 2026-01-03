package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.recording.model.entity.RecordingEntity
import java.time.Instant

data class UploadRecordingResponse(
    @JsonProperty("recordingId") val recordingId: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("projectId") val projectId: String?,
    @JsonProperty("videoUpload") val videoUpload: FileResponse,
    @JsonProperty("sensorUploads") val sensorUploads: List<SensorResponse>,
    @JsonProperty("thumbnailUpload") val thumbnailUpload: ThumbnailResponse? = null,
) {
    data class SensorResponse(
        @JsonProperty("sensorId") val sensorId: String,
        @JsonProperty("sensorIndex") val sensorIndex: Int,
        @JsonProperty("name") val name: String,
        @JsonProperty("type") val type: RecordingEntity.SensorType,
        @JsonProperty("sensor") val sensor: FileResponse,
    )

    data class FileResponse(
        @JsonProperty("filename") val filename: String,
        @JsonProperty("key") val key: String,
        @JsonProperty("uploadUrl") val uploadUrl: String,
        @JsonProperty("timestamp") val timestamp: Instant,
        @JsonProperty("requiredHeaders") val requiredHeaders: Map<String, String>,
    )

    data class ThumbnailResponse(
        @JsonProperty("uploadUrl") val uploadUrl: String,
        @JsonProperty("requiredHeaders") val requiredHeaders: Map<String, String>,
    )
}
