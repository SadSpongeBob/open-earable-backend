package com.openearable.api.recording.model.dto

import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.UploadRecordingRequest.FileRequest
import com.openearable.api.storage.model.dto.PresignedPut

data class SensorPresigned(
    val sensorId: String = "sensorIdGeneration",
    val sensorIndex: Int,
    val name: String,
    val type: RecordingEntity.Sensor.Type,
    val file: FileRequest,
    val presignedPut : PresignedPut
)
