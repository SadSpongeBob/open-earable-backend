package com.openearable.api.recording.application.service

import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.dto.SensorPresigned
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.UploadRecordingRequest
import com.openearable.api.recording.model.http.UploadRecordingResponse
import com.openearable.api.recording.model.mapper.RecordingMapper
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.storage.model.utils.S3KeyFactory
import org.springframework.stereotype.Service

@Service
class RecordingService(
    private val storageClient: StorageClient,
    private val recordingRepository: RecordingRepository,
) {
    fun uploadRecording(request: UploadRecordingRequest, userId: String): UploadRecordingResponse {
        /*
         * TODO: check for userId && request.name && projectId if theres already such recording for
         *      user
         * TODO: validate projectId exists
         * TODO: validate data size -> UploadValidator
         * TODO: add recordingId to project
         */

        val recordingId = "recordingIdGeneration"

        val sensorsPresigned = request.sensors.map { signSensor(userId, recordingId, it) }

        val videoPresigned = signVideo(userId, recordingId, request.video)
        val thumbnailPresigned =
            request.thumbnailContent?.let { signThumbnail(userId, recordingId, it) }

        val sensorEntities = sensorsPresigned.map { RecordingMapper.mapSensorPresignedToEntity(it) }

        val recordingEntity =
            RecordingMapper.mapRequestToEntity(
                request = request,
                videoKey = videoPresigned.key,
                sensors = sensorEntities,
                userId = userId,
                recordingId = recordingId,
                thumbnailKey = thumbnailPresigned?.key,
            )
        recordingRepository.save(recordingEntity)

        val sensorResponses = sensorsPresigned.map { RecordingMapper.mapToSensorResponse(it) }
        val response =
            RecordingMapper.mapEntityToUploadResponse(
                entity = recordingEntity,
                videoPresigned = videoPresigned,
                sensors = sensorResponses,
                thumbnailPresigned = thumbnailPresigned,
            )
        return response
    }

    fun completeUpload(recordingId: String, userId: String) {
        val recordingOptional = recordingRepository.findById(recordingId)
        if (recordingOptional.isPresent) {
            val recording = recordingOptional.get()
            if (recording.userId != userId) {
                throw Error()
            }

            // TODO: also check if metadata.contentType = recording.contentType.mime

            if (!validateVideo(recording.video)) throw Error()

            recording.sensors.forEach { sensor -> if (!validateSensor(sensor)) throw Error() }

            updateUploadStatus(recording, RecordingEntity.UploadStatus.COMPLETED)
        } else {
            throw Error()
        }
    }

    private fun signSensor(
        userId: String,
        recordingId: String,
        sensor: UploadRecordingRequest.SensorRequest,
    ): SensorPresigned {
        val key = S3KeyFactory.sensorKey(userId, recordingId, sensor.file.filename)
        val presignedPut = storageClient.generatePutUrl(key, sensor.file.contentType)
        return RecordingMapper.mapSensorRequestToPresigned(
            request = sensor,
            presignedPut = presignedPut,
        )
    }

    private fun signVideo(
        userId: String,
        recordingId: String,
        file: UploadRecordingRequest.FileRequest,
    ): PresignedPut {
        val videoKey = S3KeyFactory.videoKey(userId, recordingId, file.filename)

        return storageClient.generatePutUrl(videoKey, file.contentType)
    }

    private fun signThumbnail(
        userId: String,
        recordingId: String,
        thumbnailType: RecordingEntity.ContentType,
    ): PresignedPut {
        val thumbnailKey = S3KeyFactory.videoKey(userId, recordingId, "thumbnail")

        return storageClient.generatePutUrl(thumbnailKey, thumbnailType)
    }

    private fun validateVideo(video: RecordingEntity.File): Boolean {
        val videoResult = storageClient.getFileMetadata(video.key) ?: return false
        return video.filesMatch(videoResult)
    }

    private fun validateSensor(sensor: RecordingEntity.Sensor): Boolean {
        val sensorMeta = storageClient.getFileMetadata(sensor.file.key) ?: return false
        return sensor.file.filesMatch(sensorMeta)
    }

    private fun RecordingEntity.File.filesMatch(metaData: FileMetadata): Boolean {
        return this.sizeBytes >= metaData.sizeBytes && this.contentType.mime == metaData.contentType
    }

    private fun updateUploadStatus(entity: RecordingEntity, status: RecordingEntity.UploadStatus) {
        entity.uploadStatus = status
        recordingRepository.save(entity)
    }

    private fun isValid(
        request: UploadRecordingRequest.FileRequest,
        isSensor: Boolean = false,
    ): Boolean {
        if (request.sizeBytes <= 0) return false

        return when (isSensor) {
            false -> {
                (request.sizeBytes <= 2_000_000_000L &&
                    setOf(RecordingEntity.ContentType.MP4, RecordingEntity.ContentType.WEBM)
                        .contains(request.contentType))
            }

            true -> {
                (request.sizeBytes <= 50_000_000L &&
                    setOf(RecordingEntity.ContentType.JSON, RecordingEntity.ContentType.BINARY)
                        .contains(request.contentType))
            }
        }
    }
}
