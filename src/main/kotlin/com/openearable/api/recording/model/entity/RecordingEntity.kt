package com.openearable.api.recording.model.entity

import com.openearable.api.common.model.util.IdGenerator
import java.time.Instant

data class RecordingEntity(
    val recordingId: String = "recordingIdGeneration",
    val name: String,
    val thumbnailKey: String?,
    val video: File,
    val sensors: List<Sensor>,
    var projectId: String?,
    val userId: String,
    var uploadStatus: UploadStatus = UploadStatus.PENDING
    val recordingId: String = IdGenerator.generateId("rcd"),
) {
    data class Sensor(
        val sensorId: String = "sensorIdGeneration",
        val sensorIndex: Int,
        val name: String,
        val type: Type,
        val file: File,
    ) {
        enum class Type {
            HEART_RATE, THERMOMETER
        }
    }

    data class File(
        val filename: String,
        val key: String,
        val timestamp: Instant,
        val contentType: ContentType,
        val sizeBytes: Long,
    )

    enum class UploadStatus {
        PENDING,
        COMPLETED,
        FAILED,
    }

    enum class ContentType(val mime: String) {
        MP4("video/mp4"),
        WEBM("video/webm"),
        JPEG("image/jpeg"),
        PNG("image/png"),
        JSON("application/json"),
        BINARY("application/octet-stream"),
    }
}
