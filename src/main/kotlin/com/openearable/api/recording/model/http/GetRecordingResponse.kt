package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.recording.model.entity.RecordingEntity
import java.time.Instant

data class GetRecordingResponse(
    @JsonProperty("recordingId") val recordingId: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("videoUrl") val videoUrl: String,
    @JsonProperty("videoTimestamp") val videoTimestamp: Instant,
    @JsonProperty("sensors") val sensors: List<GetSensorResponse>,
    @JsonProperty("projectId") val projectId: String?,
    @JsonProperty("userId") val userId: String,
    @JsonProperty("uploadStatus") val uploadStatus: RecordingEntity.UploadStatus,
) {
    data class GetSensorResponse(
        @JsonProperty("sensorId") val sensorId: String,
        @JsonProperty("sensorIndex") val sensorIndex: Int,
        @JsonProperty("name") val name: String,
        @JsonProperty("url") val url: String,
        @JsonProperty("type") val type: RecordingEntity.SensorType,
        @JsonProperty("timestamp") val timestamp: Instant,
    )
}
