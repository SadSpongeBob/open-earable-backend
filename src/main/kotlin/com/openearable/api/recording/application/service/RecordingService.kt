package com.openearable.api.recording.application.service

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.recording.model.http.UpdateRecordingRequest
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.dto.SensorPresigned
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.DuplicateRecordingRequest
import com.openearable.api.recording.model.http.GetRecordingResponse
import com.openearable.api.recording.model.http.RecordingDto
import com.openearable.api.recording.model.http.UploadRecordingRequest
import com.openearable.api.recording.model.http.UploadRecordingResponse
import com.openearable.api.recording.model.mapper.RecordingMapper
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.storage.model.utils.S3KeyFactory
import mu.KotlinLogging
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class RecordingService(
    private val storageClient: StorageClient,
    private val recordingRepository: RecordingRepository,
    private val projectRepository: ProjectRepository,
) {
    /**
     * Initiates recording upload, creating presigned URLs for video and sensor files.
     * Ensures unique recording name within project or user scope.
     *
     * @param request Upload metadata with video, sensors, and optional project ID
     * @param userId User uploading the recording
     * @return UploadRecordingResponse with presigned URLs for file uploads
     * @author SadSpongebob
     * @author mayasjain
     */
    fun startUpload(
        request: UploadRecordingRequest,
        userId: String,
    ): Either<ResourceError, UploadRecordingResponse> {
        return Either.catch {
                if (request.projectId != null) {
                    val projectOptional = projectRepository.findById(request.projectId)
                    if (projectOptional.isPresent) {
                        val project = projectOptional.get()
                        if (
                            recordingRepository.existsByNameAndProjectId(
                                request.name,
                                request.projectId,
                            )
                        ) {
                            return@catch ResourceError.ConflictError(
                                    request.name,
                                    "Recording with name",
                                    "for project with projectId: ${request.projectId}",
                                )
                                .left()
                        }
                        val recordingId = IdGenerator.generateId("rcd")
                        project.recordingIds += recordingId
                        projectRepository.save(project)
                        createDatabaseHolder(request, userId, recordingId).right()
                    } else {
                        return@catch ResourceError.NotFoundError(
                                request.projectId,
                                "Project with projectId",
                            )
                            .left()
                    }
                } else {
                    if (
                        recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(
                            request.name,
                            userId,
                        )
                    ) {
                        return@catch ResourceError.ConflictError(
                                request.name,
                                "Recording with name",
                                "for user with userId: $userId",
                            )
                            .left()
                    }
                    createDatabaseHolder(request, userId).right()
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    /**
     * Marks upload complete after validating video and sensor file metadata against declared values.
     *
     * @param recordingId Recording being uploaded
     * @param userId User who started upload
     * @return RecordingDto with generated thumbnail URL
     * @author SadSpongebob
     */
    fun completeUpload(recordingId: String, userId: String): Either<ResourceError, RecordingDto> {
        return Either.catch {
                val recordingOptional = recordingRepository.findById(recordingId)
                if (recordingOptional.isPresent) {
                    val recording = recordingOptional.get()
                    if (recording.userId != userId) {
                        return@catch ResourceError.NotAllowedError().left()
                    }

                    if (!validateVideo(recording.video)) {
                        updateUploadStatus(recording, RecordingEntity.UploadStatus.FAILED)
                        return@catch ResourceError.BadRequestError(
                                "Uploaded video does not match the declared metadata"
                            )
                            .left()
                    }

                    recording.sensors.forEach { sensor ->
                        if (!validateSensor(sensor)) {
                            updateUploadStatus(recording, RecordingEntity.UploadStatus.FAILED)
                            return@catch ResourceError.BadRequestError(
                                    "Uploaded sensor with sensorId: ${sensor.sensorId} does not match the declared metadata"
                                )
                                .left()
                        }
                    }

                    val updatedRecording =
                        updateUploadStatus(recording, RecordingEntity.UploadStatus.COMPLETED)

                    val thumbnailUrl =
                        updatedRecording.thumbnailKey?.let { storageClient.generateGetUrl(it) }
                    RecordingMapper.mapEntityToDto(updatedRecording, thumbnailUrl).right()
                } else {
                    return@catch ResourceError.NotFoundError(
                            recordingId,
                            "Recording with recordingId",
                        )
                        .left()
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    /**
     * Updates recording name with access validation for project or user-owned recordings.
     * Ensures unique name within scope.
     *
     * @param recordingId Recording to update
     * @param request New recording name
     * @param userId User performing update (must have write access)
     * @return Updated RecordingDto
     * @author mayasjain
     */
    fun updateRecording(recordingId: String, request: UpdateRecordingRequest, userId: String): Either<ResourceError, RecordingDto> {
        return Either.catch {
                val recordingOptional = recordingRepository.findById(recordingId)
                if (recordingOptional.isPresent) {
                    val recording = recordingOptional.get()


                    val projectId = recording.projectId
                    if (projectId != null) {
                        if (!userHasProjectWriteAccess(projectId, userId)) {
                            return@catch ResourceError.NotAllowedError(
                                "User does not have write access to project with projectId: $projectId",
                            )
                                .left()
                        }
                        val nameExists = recordingRepository.findAllByUserId(userId)
                            .any { it.name == request.name && it.projectId == projectId && it.recordingId != recordingId }
                        if (nameExists) {
                            return@catch ResourceError.ConflictError(
                                request.name,
                                "Recording with name",
                                "for project with projectId: $projectId",
                            )
                                .left()
                        }
                    } else {
                        if (recording.userId != userId) {
                            return@catch ResourceError.NotAllowedError(
                                "User does not have access to recording with recordingId: $recordingId",
                            )
                                .left()
                        }
                        val nameExists = recordingRepository.findAllByUserId(userId)
                            .any { it.name == request.name && it.projectId == null && it.recordingId != recordingId }

                        if (nameExists) {
                            return@catch ResourceError.ConflictError(
                                request.name,
                                "Recording with name",
                                "for user with userId: $userId",
                            )
                                .left()
                        }
                    }

                    val updatedRecording = recording.copy(name = request.name)
                    val saved = recordingRepository.save(updatedRecording)

                    val thumbnailUrl = saved.thumbnailKey?.let { storageClient.generateGetUrl(it) }
                    RecordingMapper.mapEntityToDto(saved, thumbnailUrl).right()
                } else {
                    return@catch ResourceError.NotFoundError(
                            recordingId,
                            "Recording with recordingId",
                        )
                        .left()
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    fun getAllRecordings(userId: String): Either<ResourceError, List<RecordingDto>> {
        return Either.catch {
                recordingRepository.findAllByUserId(userId)
                    .filter { it.projectId == null }
                    .map { recording ->
                        RecordingMapper.mapEntityToDto(
                            recording,
                            recording.thumbnailKey?.let { storageClient.generateGetUrl(it) }
                        )
                    }
                    .right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    /**
     * Deletes recording and all associated S3 files (video, sensors, thumbnail).
     * Validates project write access or user ownership before deletion.
     *
     * @param recordingId Recording to delete
     * @param userId User performing deletion
     * @return Unit on success
     * @author mayasjain
     */
    fun deleteRecording(recordingId: String, userId: String): Either<ResourceError, Unit> {
        return Either.catch {
                val recordingOptional = recordingRepository.findById(recordingId)
                if (recordingOptional.isPresent) {
                    val recording = recordingOptional.get()

                    val projectId = recording.projectId
                    if (projectId != null) {
                        val project = projectRepository.findById(projectId).orElseThrow {
                            IllegalStateException("Recording has invalid projectId: $projectId")
                        }
                        if (!project.userHasWriteAccess(userId)) {
                            return@catch ResourceError.NotAllowedError(
                                "User does not have write access to project with projectId: $projectId",
                            ).left()
                        }

                        project.recordingIds -= recordingId
                        projectRepository.save(project)
                    } else {
                        if (recording.userId != userId) {
                            return@catch ResourceError.NotAllowedError().left()
                        }
                    }

                    storageClient.deleteFile(recording.video.key)

                    recording.sensors.forEach { sensor ->
                        storageClient.deleteFile(sensor.file.key)
                    }

                    recording.thumbnailKey?.let { storageClient.deleteFile(it) }

                    recordingRepository.delete(recording)
                    Unit.right()
                } else {
                    return@catch ResourceError.NotFoundError(
                            recordingId,
                            "Recording with recordingId",
                        )
                        .left()
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    /**
     * Retrieves recording with access validation and generates URLs for video and sensor files.
     *
     * @param recordingId Recording to retrieve
     * @param userId User requesting the recording
     * @return GetRecordingResponse with file URLs and metadata
     * @author SadSpongebob
     */
    fun getRecording(
        recordingId: String,
        userId: String,
    ): Either<ResourceError, GetRecordingResponse> {
        return Either.catch {
            val recordingOptional = recordingRepository.findById(recordingId)
            if (recordingOptional.isPresent) {
                val recording = recordingOptional.get()
                val projectId = recording.projectId
                if (projectId != null) {
                    if (!userHasProjectViewAccess(projectId, userId)) {
                        return@catch ResourceError.NotAllowedError(
                            "User doesn't have the required role to view this recording"
                        ).left()
                    }
                } else {
                    if (recording.userId != userId) {
                        return@catch ResourceError.NotAllowedError(
                            "User doesn't have the permission to view this recording"
                        ).left()
                    }
                }

                val videoUrl = storageClient.generateGetUrl(recording.video.key)

                val sensors = recording.sensors.map {
                    val sensorUrl = storageClient.generateGetUrl(it.file.key)
                    RecordingMapper.mapSensorToGetSensorResponse(it, sensorUrl)
                }
                RecordingMapper.mapToGetRecordingResponse(recording, videoUrl, sensors).right()
            } else {
                return@catch ResourceError.NotFoundError(
                    recordingId,
                    "Recording with recordingId",
                ).left()
            }
        }.onLeft {
            logger.error {
                "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
            }
        }.mapLeft { ResourceError.InternalError() }.flatMap { it }
    }

    /**
     * Duplicates completed recordings to project or user scope, copying all S3 files with new keys.
     * Validates write access to target project if specified.
     *
     * @param request Recording IDs and optional target project
     * @param userId User duplicating recordings
     * @return List of duplicated RecordingDto
     * @author SadSpongebob
     */
    fun duplicateRecordings(
        request: DuplicateRecordingRequest,
        userId: String,
    ): Either<ResourceError, List<RecordingDto>> {
        return Either.catch {
                val recordings = recordingRepository.findAllById(request.recordingIds)
                val projectId = request.projectId
                if (projectId != null) {
                    val projectOptional = projectRepository.findById(projectId)
                    if (projectOptional.isPresent) {
                        val project = projectOptional.get()
                        if (!project.userHasWriteAccess(userId)) {
                            return@catch ResourceError.NotAllowedError(
                                    "User doesn't have the required role to edit this recording"
                                )
                                .left()
                        }

                        val recordingsFiltered =
                            recordings.filter {
                                it.projectId == projectId &&
                                    it.uploadStatus == RecordingEntity.UploadStatus.COMPLETED
                            }

                        val updatedRecordings =
                            recordingsFiltered.map { recording ->
                                duplicateRecording(recording, userId)
                            }
                        project.recordingIds =
                            project.recordingIds.plus(updatedRecordings.map { it.recordingId })
                        recordingRepository.saveAll(updatedRecordings)
                        projectRepository.save(project)
                        updatedRecordings
                            .map { recordingEntity ->
                                val thumbnailUrl =
                                    recordingEntity.thumbnailKey?.let { key ->
                                        storageClient.generateGetUrl(key)
                                    }
                                RecordingMapper.mapEntityToDto(recordingEntity, thumbnailUrl)
                            }
                            .right()
                    } else {
                        return@catch ResourceError.NotFoundError(
                                projectId,
                                "Project with projectId",
                            )
                            .left()
                    }
                } else {
                    val recordingsFiltered =
                        recordings.filter {
                            it.projectId == null &&
                                it.userId == userId &&
                                it.uploadStatus == RecordingEntity.UploadStatus.COMPLETED
                        }
                    val updatedRecordings =
                        recordingsFiltered.map { recording ->
                            duplicateRecording(recording, userId)
                        }
                    recordingRepository.saveAll(updatedRecordings)
                    updatedRecordings
                        .map { recordingEntity ->
                            val thumbnailUrl =
                                recordingEntity.thumbnailKey?.let { key ->
                                    storageClient.generateGetUrl(key)
                                }
                            RecordingMapper.mapEntityToDto(recordingEntity, thumbnailUrl)
                        }
                        .right()
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    private fun createDatabaseHolder(
        request: UploadRecordingRequest,
        userId: String,
        recordingId: String = IdGenerator.generateId("rcd"),
    ): UploadRecordingResponse {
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
        return this.sizeBytes <= metaData.sizeBytes && this.contentType.mime == metaData.contentType
    }

    private fun updateUploadStatus(
        entity: RecordingEntity,
        status: RecordingEntity.UploadStatus,
    ): RecordingEntity {
        entity.uploadStatus = status
        return recordingRepository.save(entity)
    }

    /**
     * Duplicates recording by copying S3 objects (video, sensors, thumbnail) with new keys.
     *
     * @param recording RecordingEntity to duplicate
     * @param userId User duplicating the recording
     * @return New RecordingEntity with copied files and generated IDs
     * @author SadSpongebob
     */
    private fun duplicateRecording(recording: RecordingEntity, userId: String): RecordingEntity {
        val recordingId = IdGenerator.generateId("rcd")

        val videoKey = S3KeyFactory.videoKey(userId, recordingId, recording.video.filename)
        storageClient.copyFile(recording.video.key, videoKey)
        val video = recording.video.copy(key = videoKey)

        val sensors =
            recording.sensors.map { sensor ->
                val sensorId = IdGenerator.generateId("sns")
                val sensorKey = S3KeyFactory.sensorKey(userId, recordingId, sensor.file.filename)
                storageClient.copyFile(sensor.file.key, sensorKey)
                val sensorFile = sensor.file.copy(key = sensorKey)
                sensor.copy(sensorId = sensorId, file = sensorFile)
            }

        val thumbnailKey =
            recording.thumbnailKey?.let { oldKey ->
                val newKey = S3KeyFactory.videoKey(userId, recordingId, "thumbnail")
                storageClient.copyFile(oldKey, newKey)
                newKey
            }

        return recording.copy(
            recordingId = recordingId,
            sensors = sensors,
            video = video,
            thumbnailKey = thumbnailKey,
            userId = userId
        )
    }

    private fun userHasProjectWriteAccess(projectId: String, userId: String): Boolean {
        val project = projectRepository.findById(projectId).orElseThrow {
            IllegalStateException("Recording has invalid projectId: $projectId")
        }

        return project.userHasWriteAccess(userId)
    }

    private fun userHasProjectViewAccess(projectId: String, userId: String): Boolean {
        val project = projectRepository.findById(projectId).orElseThrow {
            IllegalStateException("Recording has invalid projectId: $projectId")
        }

        return project.userHasViewAccess(userId)
    }

    private fun ProjectEntity.userHasViewAccess(userId: String): Boolean {
        return this.users.find { it.userId == userId } != null
    }

    private fun ProjectEntity.userHasWriteAccess(userId: String): Boolean {
        val user = this.users.find { it.userId == userId }
        return user != null && user.role != ProjectEntity.ProjectRole.VIEWER
    }
}
