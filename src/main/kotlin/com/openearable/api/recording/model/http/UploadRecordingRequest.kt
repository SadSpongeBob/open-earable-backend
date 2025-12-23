package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.model.dto.ContentType
import java.time.Instant

@JsonIgnoreProperties(ignoreUnknown = true)
data class UploadRecordingRequest(
    val name: String,
    val video: FileRequest,
    val sensors: List<SensorRequest> = emptyList(),
    val projectId: String? = null,
    val thumbnailContent: ContentType? = null,
) {
    data class SensorRequest(
        val sensorIndex: Int,
        val name: String,
        val type: RecordingEntity.Sensor.Type,
        val file: FileRequest,
    )

    data class FileRequest(
        val filename: String,
        val contentType: ContentType,
        val sizeBytes: Long,
        val timestamp: Instant,
    )

    fun isValid(): Boolean {
        val indices = this.sensors.map { it.sensorIndex }
        return indices.distinct().size == indices.size
    }
}
