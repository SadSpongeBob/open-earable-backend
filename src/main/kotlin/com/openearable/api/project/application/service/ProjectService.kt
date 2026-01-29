package com.openearable.api.project.application.service

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.MoveRecordingRequest
import com.openearable.api.project.model.http.ProjectDto
import com.openearable.api.project.model.http.ProjectMetadata
import com.openearable.api.project.model.http.ProjectUserDto
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.project.model.mapper.ProjectMapper
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.RecordingDto
import com.openearable.api.recording.model.mapper.RecordingMapper
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.utils.S3KeyFactory
import com.openearable.api.user.interfaces.out.UserRepository
import kotlin.jvm.optionals.getOrNull
import mu.KotlinLogging
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class ProjectService(
    private val projectRepository: ProjectRepository,
    private val recordingRepository: RecordingRepository,
    private val storageClient: StorageClient,
    private val userRepository: UserRepository,
) {
    fun createProject(
        request: CreateProjectRequest,
        userId: String,
    ): Either<ResourceError, ProjectDto> {
        return Either.catch {
                if (existsByNameAndUserId(request.name, userId)) {
                    return@catch ResourceError.ConflictError(
                            request.name,
                            "Project with name",
                            "for user with userId: $userId",
                        )
                        .left()
                }

                val entity =
                    projectRepository.save(ProjectMapper.mapCreateRequestToEntity(request, userId))
                ProjectMapper.mapEntityToDto(entity, emptyList()).right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    fun getAllProjects(userId: String): Either<ResourceError, List<ProjectMetadata>> {
        return Either.catch {
                val projects = projectRepository.findAllByUserId(userId)
                projects.map { project -> ProjectMapper.mapEntityToMeta(project) }.right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    fun getProject(projectId: String): Either<ResourceError, ProjectDto> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isPresent) {
                    val project = projectOptional.get()
                    val recordings = getAllRecordings(project.recordingIds)
                    ProjectMapper.mapEntityToDto(project, recordings).right()
                } else {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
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

    fun updateProject(
        projectId: String,
        request: UpdateProjectRequest,
        userId: String,
    ): Either<ResourceError, ProjectMetadata> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isPresent) {
                    val project = projectOptional.get()
                    if (!project.hasWriteAccess(userId)) {
                        return@catch ResourceError.NotAllowedError(
                                "User doesn't have the required role to do that"
                            )
                            .left()
                    }
                    val updatedEntity = ProjectMapper.updateProject(project, request)
                    projectRepository.save(updatedEntity)
                    ProjectMapper.mapEntityToMeta(updatedEntity).right()
                } else {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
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

    fun getProjectUsers(projectId: String): Either<ResourceError, List<ProjectUserDto>> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isPresent) {
                    val project = projectOptional.get()
                    project.users
                        .mapNotNull { projectUser ->
                            val user =
                                userRepository.findById(projectUser.userId).getOrNull()
                                    ?: return@mapNotNull null

                            val thumbnailUrl =
                                user.pictureKey?.let { storageClient.generateGetUrl(it) }

                            ProjectMapper.mapUserToProjectUser(user, thumbnailUrl, projectUser.role)
                        }
                        .right()
                } else {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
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

    fun deleteProject(projectId: String, userId: String): Either<ResourceError, Unit> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isPresent) {
                    val project = projectOptional.get()
                    if (project.ownerId != userId) {
                        return@catch ResourceError.NotAllowedError(
                                "Only owners can delete projects"
                            )
                            .left()
                    }

                    val recordings = recordingRepository.findAllById(project.recordingIds)

                    recordings.forEach { recording ->
                        storageClient.deleteFile(recording.video.key)
                        recording.thumbnailKey?.let { storageClient.deleteFile(it) }

                        recording.sensors.forEach { sensor ->
                            storageClient.deleteFile(sensor.file.key)
                        }
                    }

                    recordingRepository.deleteAll(recordings)
                    projectRepository.delete(project).right()
                } else {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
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

    fun duplicateProject(
        projectId: String,
        userId: String,
    ): Either<ResourceError, ProjectMetadata> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isEmpty) {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
                        .left()
                }

                val originalProject = projectOptional.get()

                if (!originalProject.users.any { it.userId == userId }) {
                    return@catch ResourceError.NotAllowedError(
                            "User is not a member of this project"
                        )
                        .left()
                }

                val duplicatedEntity =
                    ProjectMapper.duplicateEntity(originalProject, emptyList(), userId)
                val savedProject = projectRepository.save(duplicatedEntity)

                val duplicateRecordingsResult =
                    duplicateProjectRecordings(
                        originalProject.recordingIds,
                        savedProject.projectId,
                        userId,
                    )

                duplicateRecordingsResult.fold(
                    ifLeft = { error ->
                        logger.error {
                            "Failed to duplicate recordings for project: $projectId. Error: ${error.message}"
                        }
                        return@catch error.left()
                    },
                    ifRight = { recordingIds ->
                        savedProject.recordingIds = recordingIds
                        val finalProject = projectRepository.save(savedProject)

                        ProjectMapper.mapEntityToMeta(finalProject).right()
                    },
                )
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    fun moveRecordings(
        request: MoveRecordingRequest,
        userId: String,
    ): Either<ResourceError, ProjectDto> {
        return Either.catch {
                val recordingsToMove = recordingRepository.findAllById(request.recordingIds)

                val projectOwnedRecordings = recordingsToMove.filter { it.projectId != null }

                val sourceProjectIds = projectOwnedRecordings.mapNotNull { it.projectId }.distinct()

                var sourceProject: ProjectEntity? = null
                if (projectOwnedRecordings.isNotEmpty()) {
                    if (sourceProjectIds.size > 1) {
                        return@catch ResourceError.BadRequestError(
                                "Recordings (${request.recordingIds.joinToString(",")}) do not all belong to the same source project"
                            )
                            .left()
                    }

                    val sourceProjectId = sourceProjectIds.first()
                    sourceProject =
                        projectRepository.findById(sourceProjectId).orElseThrow {
                            IllegalStateException(
                                "Source project with projectId '$sourceProjectId' must exist if recordings reference it"
                            )
                        }

                    if (!sourceProject.hasWriteAccess(userId)) {
                        return@catch ResourceError.NotAllowedError(
                                "User doesn't have write access to move recordings from this project"
                            )
                            .left()
                    }

                    sourceProject.recordingIds =
                        sourceProject.recordingIds.minus(
                            projectOwnedRecordings.map { it.recordingId }
                        )
                    projectRepository.save(sourceProject)
                }

                if (request.targetProjectId == null) {
                    recordingsToMove.forEach { it.projectId = null }
                    recordingRepository.saveAll(recordingsToMove)
                    if (sourceProject != null) {
                        val allRecordings = getAllRecordings(sourceProject.recordingIds)
                        ProjectMapper.mapEntityToDto(sourceProject, allRecordings).right()
                    } else {
                        return@catch ResourceError.BadRequestError(
                                "Cannot move recordings to projectless when they are not from any project"
                            )
                            .left()
                    }
                } else {
                    val targetProjectOptional = projectRepository.findById(request.targetProjectId)
                    if (targetProjectOptional.isEmpty) {
                        return@catch ResourceError.NotFoundError(
                                request.targetProjectId,
                                "Target project with projectId",
                            )
                            .left()
                    }
                    val targetProject = targetProjectOptional.get()

                    if (!targetProject.hasWriteAccess(userId)) {
                        return@catch ResourceError.NotAllowedError(
                                "User doesn't have write access to move recordings to this project"
                            )
                            .left()
                    }

                    recordingsToMove.forEach { it.projectId = request.targetProjectId }
                    recordingRepository.saveAll(recordingsToMove)

                    targetProject.recordingIds =
                        targetProject.recordingIds.plus(recordingsToMove.map { it.recordingId })
                    projectRepository.save(targetProject)

                    val allRecordings = getAllRecordings(targetProject.recordingIds)
                    ProjectMapper.mapEntityToDto(targetProject, allRecordings).right()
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

    private fun existsByNameAndUserId(name: String, userId: String): Boolean {
        return projectRepository.findAllByUserId(userId).find { it.projectName == name } != null
    }

    private fun getAllRecordings(recordingIds: List<String>): List<RecordingDto> {
        val recordings = recordingRepository.findAllById(recordingIds)
        return recordings.map { recording ->
            val thumbnailUrl = recording.thumbnailKey?.let { storageClient.generateGetUrl(it) }
            RecordingMapper.mapEntityToDto(recording, thumbnailUrl)
        }
    }

    private fun ProjectEntity.hasWriteAccess(userId: String): Boolean {
        val user = this.users.find { it.userId == userId }
        return user != null && user.role != ProjectEntity.ProjectRole.VIEWER
    }

    private fun duplicateProjectRecordings(
        recordingIds: List<String>,
        targetProjectId: String?,
        userId: String,
    ): Either<ResourceError, List<String>> {
        if (recordingIds.isEmpty()) {
            return emptyList<String>().right()
        }

        return Either.catch {
                val recordings = recordingRepository.findAllById(recordingIds)
                val recordingsFiltered =
                    recordings.filter { it.uploadStatus == RecordingEntity.UploadStatus.COMPLETED }

                val duplicatedRecordings =
                    recordingsFiltered.map { recording ->
                        duplicateRecording(recording, userId, targetProjectId)
                    }

                recordingRepository.saveAll(duplicatedRecordings)
                duplicatedRecordings.map { it.recordingId }.right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    private fun duplicateRecording(
        recording: RecordingEntity,
        userId: String,
        projectId: String?,
    ): RecordingEntity {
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
            projectId = projectId,
        )
    }
}
