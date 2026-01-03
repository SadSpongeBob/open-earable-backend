package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.recording.model.entity.RecordingEntity
import jakarta.validation.Valid
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.PastOrPresent
import jakarta.validation.constraints.Positive
import java.time.Instant

@JsonIgnoreProperties(ignoreUnknown = true)
data class UploadRecordingRequest(
    @JsonProperty("name") @field:NotBlank val name: String,
    @JsonProperty("video") @field:Valid val video: FileRequest,
    @JsonProperty("sensors") @field:Valid val sensors: List<SensorRequest> = emptyList(),
    @JsonProperty("projectId") val projectId: String? = null,
    @JsonProperty("thumbnailContent") val thumbnailContent: RecordingEntity.ContentType? = null,
) {
    data class SensorRequest(
        @JsonProperty("sensorIndex") val sensorIndex: Int,
        @JsonProperty("name") @field:NotBlank val name: String,
        @JsonProperty("type") val type: RecordingEntity.Sensor.Type,
        @JsonProperty("file") @field:Valid val file: FileRequest,
    ) {
        @AssertTrue(message = "Sensor is not valid")
        @JsonIgnore
        fun isValid(): Boolean {
            return file.sizeBytes <= 50_000_000L &&
                setOf(RecordingEntity.ContentType.JSON, RecordingEntity.ContentType.BINARY)
                    .contains(file.contentType)
        }
    }

    data class FileRequest(
        @JsonProperty("filename") @field:NotBlank val filename: String,
        @JsonProperty("contentType") val contentType: RecordingEntity.ContentType,
        @JsonProperty("sizeBytes") @field:Positive val sizeBytes: Long,
        @JsonProperty("timestamp") @field:PastOrPresent val timestamp: Instant,
    )

    @AssertTrue(message = "sensorIndex values must be unique")
    @JsonIgnore
    fun isValid(): Boolean {
        val indices = this.sensors.map { it.sensorIndex }
        return indices.distinct().size == indices.size
    }

    @AssertTrue(message = "Video is not valid")
    @JsonIgnore
    fun isVideoValid(): Boolean {
        return video.sizeBytes <= 2_000_000_000L &&
            setOf(RecordingEntity.ContentType.MP4, RecordingEntity.ContentType.WEBM)
                .contains(video.contentType)
    }
}
