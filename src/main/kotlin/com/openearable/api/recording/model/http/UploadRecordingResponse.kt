package com.openearable.api.recording.model.http

import com.openearable.api.recording.model.entity.RecordingEntity
import java.time.Instant

data class UploadRecordingResponse(
    val recordingId: String,
    val name: String,
    val projectId: String?,
    val videoUpload: FileResponse,
    val sensorUploads: List<SensorResponse>,
    val thumbnailUpload: ThumbnailResponse? = null,
) {
    data class SensorResponse(
        val sensorId: String,
        val sensorIndex: Int,
        val name: String,
        val type: RecordingEntity.Sensor.Type,
        val file: FileResponse,
    )

    data class FileResponse(
        val filename: String,
        val key: String,
        val uploadUrl: String,
        val timestamp: Instant,
        val requiredHeaders: Map<String, String>,
    )

    data class ThumbnailResponse(
        val uploadUrl: String,
        val requiredHeaders: Map<String, String>,
    )
}
