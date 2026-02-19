package com.openearable.api.project.application.service

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.AddProjectUserRequest
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.MoveRecordingRequest
import com.openearable.api.project.model.http.ProjectDto
import com.openearable.api.project.model.http.ProjectMetadata
import com.openearable.api.project.model.http.ProjectUserDto
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.project.model.http.UpdateProjectUserRequest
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
    /**
     * Creates a new project for the user, ensuring unique project name.
     *
     * @param request Project creation details
     * @param userId User creating the project
     * @return ProjectDto with empty recordings list
     * @author SadSpongebob
     */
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

    /**
     * Updates project details if user has write access.
     *
     * @param projectId Project to update
     * @param request Updated project data
     * @param userId User performing update
     * @return Updated ProjectMetadata
     * @author SadSpongebob
     */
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
                    mapProjectUsersToProjectUserDtos(project.users).right()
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

    /**
     * Adds a user to project, checking membership and ownership permissions.
     *
     * @param projectId Project to add user to
     * @param request User email and role to add
     * @param userId Current user (must be owner)
     * @return Updated list of ProjectUserDto
     * @author mayasjain
     */
    fun addUser(
        projectId: String,
        request: AddProjectUserRequest,
        userId: String,
    ): Either<ResourceError, List<ProjectUserDto>> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isEmpty) {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
                        .left()
                }

                val project = projectOptional.get()

                if (project.ownerId != userId) {
                    return@catch ResourceError.NotAllowedError(
                            "Only project owners can add users to projects"
                        )
                        .left()
                }

                val userToAddOptional =
                    userRepository.findByEmailAddress(request.emailAddress.lowercase().trim())
                if (userToAddOptional.isEmpty) {
                    return@catch ResourceError.NotFoundError(
                            request.emailAddress,
                            "User with emailAddress",
                        )
                        .left()
                }

                val userToAdd = userToAddOptional.get()

                if (project.users.any { it.userId == userToAdd.userId }) {
                    return@catch ResourceError.ConflictError(
                            userToAdd.userId,
                            "User",
                            "is already a member of this project",
                        )
                        .left()
                }

                project.users =
                    project.users.plus(
                        ProjectEntity.ProjectUser(userId = userToAdd.userId, role = request.role)
                    )

                projectRepository.save(project)

                mapProjectUsersToProjectUserDtos(project.users).right()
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
     * Updates a project member's role, preventing OWNER role assignment.
     *
     * @param projectId Project containing user
     * @param request User ID and new role
     * @param userId Current user (must be owner)
     * @return Updated list of ProjectUserDto
     */
    fun updateUserRole(
        projectId: String,
        request: UpdateProjectUserRequest,
        userId: String,
    ): Either<ResourceError, List<ProjectUserDto>> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isEmpty) {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
                        .left()
                }

                val project = projectOptional.get()

                if (project.ownerId != userId) {
                    return@catch ResourceError.BadRequestError(
                            "User doesn't have the required permission to change user roles"
                        )
                        .left()
                }

                if (request.role == ProjectEntity.ProjectRole.OWNER) {
                    return@catch ResourceError.BadRequestError(
                            "Cannot assign OWNER role to project members"
                        )
                        .left()
                }

                val projectUser = project.users.find { it.userId == request.userId }
                if (projectUser == null) {
                    return@catch ResourceError.NotFoundError(request.userId, "User").left()
                }

                val updatedProjectUser = projectUser.copy(role = request.role)
                project.users =
                    project.users.map {
                        if (it.userId == request.userId) updatedProjectUser else it
                    }

                projectRepository.save(project)

                mapProjectUsersToProjectUserDtos(project.users).right()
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
     * Deletes project and all associated recordings and storage files. Only owner can delete.
     *
     * @param projectId Project to delete
     * @param userId Current user (must be owner)
     * @return Unit on success
     */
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

    /**
     * Removes user from project. Owner cannot leave.
     *
     * @param projectId Project to leave
     * @param userId User leaving the project
     * @return Unit on success
     */
    fun leaveProject(projectId: String, userId: String): Either<ResourceError, Unit> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isEmpty) {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
                        .left()
                }

                val project = projectOptional.get()

                if (project.ownerId == userId) {
                    return@catch ResourceError.BadRequestError(
                            "Project owner cannot leave the project"
                        )
                        .left()
                }

                val projectUser = project.users.find { it.userId == userId }
                if (projectUser == null) {
                    return@catch ResourceError.NotFoundError(userId, "User").left()
                }

                project.users = project.users.minus(projectUser)

                projectRepository.save(project)
                Unit.right()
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
     * Removes a user from project. Only owner can remove members.
     *
     * @param projectId Project to remove user from
     * @param objectId User ID to remove
     * @param userId Current user (must be owner)
     * @return Unit on success
     */
    fun removeUser(
        projectId: String,
        objectId: String,
        userId: String,
    ): Either<ResourceError, Unit> {
        return Either.catch {
                val projectOptional = projectRepository.findById(projectId)
                if (projectOptional.isEmpty) {
                    return@catch ResourceError.NotFoundError(projectId, "Project with projectId")
                        .left()
                }

                val project = projectOptional.get()

                if (project.ownerId != userId) {
                    return@catch ResourceError.NotAllowedError(
                            "Only project owners can remove members from projects"
                        )
                        .left()
                }

                val projectUser = project.users.find { it.userId == objectId }
                if (projectUser == null) {
                    return@catch ResourceError.NotFoundError(objectId, "User").left()
                }

                project.users = project.users.minus(projectUser)

                projectRepository.save(project)
                Unit.right()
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
     * Duplicates project with all completed recordings and files. User must be project member.
     *
     * @param projectId Project to duplicate
     * @param userId Current user (must be member)
     * @return ProjectMetadata of duplicated project
     */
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

                val duplicatedRecordings =
                    duplicateProjectRecordings(
                        originalProject.recordingIds,
                        userId,
                        duplicatedEntity.projectId,
                    )
                duplicatedEntity.recordingIds = duplicatedRecordings.map { it.recordingId }
                val savedProject = projectRepository.save(duplicatedEntity)

                ProjectMapper.mapEntityToMeta(savedProject).right()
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
     * Moves recordings between projects or to unassigned. Requires write access to source/target
     * projects.
     *
     * @param request Recording IDs and target project
     * @param userId Current user
     * @return Updated RecordingDto list
     */
    fun moveRecordings(
        request: MoveRecordingRequest,
        userId: String,
    ): Either<ResourceError, List<RecordingDto>> {
        return Either.catch {
                val recordingsToMove = recordingRepository.findAllById(request.recordingIds)

                val projectOwnedRecordings = recordingsToMove.filter { it.projectId != null }

                val sourceProjectIds = projectOwnedRecordings.mapNotNull { it.projectId }.distinct()

                if (projectOwnedRecordings.isNotEmpty()) {
                    if (sourceProjectIds.size > 1) {
                        return@catch ResourceError.BadRequestError(
                                "Recordings (${request.recordingIds.joinToString(",")}) do not all belong to the same source project"
                            )
                            .left()
                    }

                    val sourceProjectId = sourceProjectIds.first()
                    val sourceProject =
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
                }

                mapRecordingEntitiesToDtos(recordingsToMove).right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    private fun mapProjectUsersToProjectUserDtos(
        projectUsers: List<ProjectEntity.ProjectUser>
    ): List<ProjectUserDto> {
        return projectUsers.mapNotNull { projectUser ->
            val user =
                userRepository.findById(projectUser.userId).getOrNull() ?: return@mapNotNull null

            val thumbnailUrl = user.pictureKey?.let { storageClient.generateGetUrl(it) }

            ProjectMapper.mapUserToProjectUser(user, thumbnailUrl, projectUser.role)
        }
    }

    private fun existsByNameAndUserId(name: String, userId: String): Boolean {
        return projectRepository.findAllByUserId(userId).find { it.projectName == name } != null
    }

    private fun getAllRecordings(recordingIds: List<String>): List<RecordingDto> {
        val recordings = recordingRepository.findAllById(recordingIds)
        return mapRecordingEntitiesToDtos(recordings)
    }

    private fun mapRecordingEntitiesToDtos(
        recordingEntities: Iterable<RecordingEntity>
    ): List<RecordingDto> {
        return recordingEntities.map { recording ->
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
        userId: String,
        targetProjectId: String,
    ): List<RecordingEntity> {
        val recordings = recordingRepository.findAllById(recordingIds).toList()
        val duplicatedRecordings = filterAndDuplicateRecordings(recordings, userId, targetProjectId)
        recordingRepository.saveAll(duplicatedRecordings)
        return duplicatedRecordings
    }

    private fun filterAndDuplicateRecordings(
        recordings: List<RecordingEntity>,
        userId: String,
        targetProjectId: String,
    ): List<RecordingEntity> {
        return recordings
            .filter { it.uploadStatus == RecordingEntity.UploadStatus.COMPLETED }
            .map { recording -> duplicateRecording(recording, userId, targetProjectId) }
    }

    private fun duplicateRecording(
        recording: RecordingEntity,
        userId: String,
        targetProjectId: String,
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
            projectId = targetProjectId,
        )
    }
}
