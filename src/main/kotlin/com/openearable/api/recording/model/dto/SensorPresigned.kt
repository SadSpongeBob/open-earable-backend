package com.openearable.api.recording.model.dto

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.UploadRecordingRequest.FileRequest
import com.openearable.api.storage.model.dto.PresignedPut

data class SensorPresigned(
    val sensorId: String = IdGenerator.generateId("sns"),
    val sensorIndex: Int,
    val name: String,
    val type: RecordingEntity.SensorType,
    val file: FileRequest,
    val presignedPut : PresignedPut
)
