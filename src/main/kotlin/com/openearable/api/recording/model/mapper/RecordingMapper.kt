package com.openearable.api.recording.model.mapper

import com.openearable.api.recording.model.dto.SensorPresigned
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.GetRecordingResponse
import com.openearable.api.recording.model.http.RecordingDto
import com.openearable.api.recording.model.http.UpdateRecordingRequest
import com.openearable.api.recording.model.http.UploadRecordingRequest
import com.openearable.api.recording.model.http.UploadRecordingResponse
import com.openearable.api.storage.model.dto.PresignedPut

object RecordingMapper {
    fun mapRequestToEntity(
        request: UploadRecordingRequest,
        videoKey: String,
        sensors: List<RecordingEntity.Sensor>,
        userId: String,
        recordingId: String,
        thumbnailKey: String?,
    ): RecordingEntity =
        RecordingEntity(
            recordingId = recordingId,
            name = request.name,
            video = mapRequestToFile(request = request.video, key = videoKey),
            sensors = sensors,
            projectId = request.projectId,
            userId = userId,
            thumbnailKey = thumbnailKey,
        )

    fun copyEntity(request: UpdateRecordingRequest, entity: RecordingEntity): RecordingEntity =
        entity.copy(name = request.name)

    fun mapEntityToDto(entity: RecordingEntity, thumbnailUrl: String?): RecordingDto =
        RecordingDto(
            recordingId = entity.recordingId,
            name = entity.name,
            thumbnailUrl = thumbnailUrl,
            videoTimestamp = entity.video.timestamp,
            projectId = entity.projectId,
            userId = entity.userId,
            uploadStatus = entity.uploadStatus,
        )

    fun mapEntityToUploadResponse(
        entity: RecordingEntity,
        videoPresigned: PresignedPut,
        sensors: List<UploadRecordingResponse.SensorResponse>,
        thumbnailPresigned: PresignedPut?,
    ): UploadRecordingResponse =
        UploadRecordingResponse(
            recordingId = entity.recordingId,
            name = entity.name,
            projectId = entity.projectId,
            videoUpload = mapToFileResponse(entity.video, videoPresigned),
            sensorUploads = sensors,
            thumbnailUpload = mapToThumbnailResponse(thumbnailPresigned),
        )

    fun mapSensorRequestToPresigned(
        request: UploadRecordingRequest.SensorRequest,
        presignedPut: PresignedPut,
    ): SensorPresigned =
        SensorPresigned(
            sensorIndex = request.sensorIndex,
            name = request.name,
            type = request.type,
            file = request.file,
            presignedPut = presignedPut,
        )

    fun mapSensorPresignedToEntity(presigned: SensorPresigned): RecordingEntity.Sensor =
        RecordingEntity.Sensor(
            sensorId = presigned.sensorId,
            name = presigned.name,
            type = presigned.type,
            file = mapRequestToFile(request = presigned.file, key = presigned.presignedPut.key),
            sensorIndex = presigned.sensorIndex,
        )

    fun mapToSensorResponse(sensor: SensorPresigned): UploadRecordingResponse.SensorResponse =
        UploadRecordingResponse.SensorResponse(
            sensorId = sensor.sensorId,
            name = sensor.name,
            type = sensor.type,
            sensor =
                UploadRecordingResponse.FileResponse(
                    filename = sensor.file.filename,
                    key = sensor.presignedPut.key,
                    uploadUrl = sensor.presignedPut.url,
                    timestamp = sensor.file.timestamp,
                    requiredHeaders = sensor.presignedPut.requiredHeaders,
                ),
            sensorIndex = sensor.sensorIndex,
        )

    fun mapSensorToGetSensorResponse(
        sensor: RecordingEntity.Sensor,
        getUrl: String
    ): GetRecordingResponse.GetSensorResponse =
        GetRecordingResponse.GetSensorResponse(
            sensorId = sensor.sensorId,
            sensorIndex = sensor.sensorIndex,
            name = sensor.name,
            url = getUrl,
            type = sensor.type,
            timestamp = sensor.file.timestamp,
        )

    fun mapToGetRecordingResponse(
        recording: RecordingEntity,
        videoGetUrl: String,
        sensors: List<GetRecordingResponse.GetSensorResponse>
    ): GetRecordingResponse = GetRecordingResponse(
        recordingId = recording.recordingId,
        name = recording.name,
        videoUrl = videoGetUrl,
        videoTimestamp = recording.video.timestamp,
        sensors = sensors,
        projectId = recording.projectId,
        userId = recording.userId,
        uploadStatus = recording.uploadStatus,
    )

    private fun mapRequestToFile(
        request: UploadRecordingRequest.FileRequest,
        key: String,
    ): RecordingEntity.File =
        RecordingEntity.File(
            filename = request.filename,
            contentType = request.contentType,
            key = key,
            timestamp = request.timestamp,
            sizeBytes = request.sizeBytes,
        )

    private fun mapToFileResponse(
        file: RecordingEntity.File,
        presignedPut: PresignedPut,
    ): UploadRecordingResponse.FileResponse =
        UploadRecordingResponse.FileResponse(
            filename = file.filename,
            key = file.key,
            uploadUrl = presignedPut.url,
            timestamp = file.timestamp,
            requiredHeaders = presignedPut.requiredHeaders,
        )

    private fun mapToThumbnailResponse(
        thumbnailPresigned: PresignedPut?
    ): UploadRecordingResponse.ThumbnailResponse? =
        thumbnailPresigned?.let {
            UploadRecordingResponse.ThumbnailResponse(
                uploadUrl = it.url,
                requiredHeaders = it.requiredHeaders,
            )
        }
}
