package com.openearable.api.project.application.service

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.MoveRecordingRequest
import com.openearable.api.project.model.http.ProjectDto
import com.openearable.api.project.model.http.ProjectMetadata
import com.openearable.api.project.model.http.ProjectUserDto
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.project.model.mapper.ProjectMapper
import com.openearable.api.recording.application.service.RecordingService
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.http.DuplicateRecordingRequest
import com.openearable.api.recording.model.http.RecordingDto
import com.openearable.api.recording.model.mapper.RecordingMapper
import com.openearable.api.storage.interfaces.out.StorageClient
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
    private val recordingService: RecordingService,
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

    fun duplicateProjects(
        projectIds: List<String>,
        userId: String,
    ): Either<ResourceError, List<ProjectMetadata>> {
        return Either.catch {
                val duplicatedProjects = mutableListOf<ProjectMetadata>()

                projectIds.forEach { projectId ->
                    try {
                        val projectOptional = projectRepository.findById(projectId)
                        if (projectOptional.isPresent) {
                            val originalProject = projectOptional.get()

                            if (!originalProject.users.any { it.userId == userId }) {
                                logger.warn {
                                    "User is not a member of project: $projectId. Skipping duplication."
                                }
                                return@forEach
                            }

                            val duplicatedName =
                                generateUniqueName(originalProject.projectName, userId)
                            val duplicatedEntity =
                                ProjectMapper.mapDuplicateProjectToEntity(duplicatedName, userId)

                            val savedProject = projectRepository.save(duplicatedEntity)

                            // Duplicate recordings if original project has any
                            val duplicateRecordingsResult =
                                duplicateProjectRecordings(
                                    originalProject.recordingIds,
                                    savedProject.projectId,
                                    userId,
                                )

                            duplicateRecordingsResult.fold(
                                ifLeft = { error ->
                                    logger.warn {
                                        "Failed to duplicate recordings for project: $projectId. Error: ${error.message}"
                                    }
                                    return@forEach
                                },
                                ifRight = { recordingIds ->
                                    savedProject.recordingIds = recordingIds
                                    projectRepository.save(savedProject)
                                    duplicatedProjects.add(
                                        ProjectMapper.mapEntityToMeta(savedProject)
                                    )
                                },
                            )
                        } else {
                            logger.warn { "Project not found: $projectId. Skipping duplication." }
                        }
                    } catch (e: Exception) {
                        logger.error(e) {
                            "Unexpected error while duplicating project: $projectId. Continuing with remaining projects."
                        }
                    }
                }

                duplicatedProjects.right()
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
                val recordingsToMove =
                    recordingRepository.findAllById(request.recordingIds).toList()

                val sourceProjectIds = recordingsToMove.mapNotNull { it.projectId }.distinct()
                if (sourceProjectIds.isEmpty() || recordingsToMove.any { it.projectId == null }) {
                    return@catch ResourceError.BadRequestError(
                            "Recordings (${request.recordingIds.joinToString(",")}) do not belong to any project"
                        )
                        .left()
                }
                if (sourceProjectIds.size > 1) {
                    return@catch ResourceError.BadRequestError(
                            "Recordings (${request.recordingIds.joinToString(",")}) do not all belong to the same source project"
                        )
                        .left()
                }

                val sourceProjectId = sourceProjectIds.first()
                val sourceProjectOptional = projectRepository.findById(sourceProjectId)
                if (sourceProjectOptional.isEmpty) {
                    return@catch ResourceError.NotFoundError(
                            sourceProjectId,
                            "Source project with projectId",
                        )
                        .left()
                }
                val sourceProject = sourceProjectOptional.get()

                if (!sourceProject.hasWriteAccess(userId)) {
                    return@catch ResourceError.NotAllowedError(
                            "User doesn't have write access to move recordings from this project"
                        )
                        .left()
                }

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

                val movedRecordingIds = recordingsToMove.map { it.recordingId }
                sourceProject.recordingIds =
                    sourceProject.recordingIds.filter { !movedRecordingIds.contains(it) }
                projectRepository.save(sourceProject)

                val newRecordingIds = targetProject.recordingIds.toMutableList()
                newRecordingIds.addAll(recordingsToMove.map { it.recordingId })
                targetProject.recordingIds = newRecordingIds
                projectRepository.save(targetProject)

                val movedRecordingDtos =
                    recordingsToMove.map { recording ->
                        val thumbnailUrl =
                            recording.thumbnailKey?.let { storageClient.generateGetUrl(it) }
                        RecordingMapper.mapEntityToDto(recording, thumbnailUrl)
                    }

                val existingRecordingIds =
                    targetProject.recordingIds.filter { !movedRecordingIds.contains(it) }
                val existingRecordingDtos = getAllRecordings(existingRecordingIds)

                val allRecordings = movedRecordingDtos + existingRecordingDtos
                ProjectMapper.mapEntityToDto(targetProject, allRecordings).right()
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

    private fun generateUniqueName(baseName: String, userId: String): String {
        var uniqueName = "$baseName - Copy"
        var counter = 1
        while (existsByNameAndUserId(uniqueName, userId)) {
            uniqueName = "$baseName - Copy ($counter)"
            counter++
        }
        return uniqueName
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
        targetProjectId: String,
        userId: String,
    ): Either<ResourceError, List<String>> {
        if (recordingIds.isEmpty()) {
            return emptyList<String>().right()
        }

        return recordingService
            .duplicateRecordings(
                DuplicateRecordingRequest(recordingIds = recordingIds, projectId = targetProjectId),
                userId,
            )
            .map { duplicatedRecordings -> duplicatedRecordings.map { it.recordingId } }
    }
}
