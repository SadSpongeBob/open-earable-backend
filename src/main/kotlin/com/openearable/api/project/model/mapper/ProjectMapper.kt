package com.openearable.api.project.model.mapper

import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.ProjectDto
import com.openearable.api.project.model.http.ProjectMetadata
import com.openearable.api.project.model.http.ProjectUserDto
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.recording.model.http.RecordingDto
import com.openearable.api.user.model.entity.UserEntity

object ProjectMapper {
    fun mapCreateRequestToEntity(request: CreateProjectRequest, userId: String): ProjectEntity =
        ProjectEntity(
            projectName = request.name,
            users =
                listOf(
                    ProjectEntity.ProjectUser(
                        userId = userId,
                        role = ProjectEntity.ProjectRole.OWNER,
                    )
                ),
            ownerId = userId,
        )

    fun updateProject(entity: ProjectEntity, request: UpdateProjectRequest): ProjectEntity =
        entity.copy(projectName = request.name)

    fun mapEntityToMeta(entity: ProjectEntity): ProjectMetadata =
        ProjectMetadata(
            projectId = entity.projectId,
            name = entity.projectName,
            recordingAmount = entity.recordingIds.size,
            userAmount = entity.users.size,
        )

    fun mapEntityToDto(entity: ProjectEntity, recordings: List<RecordingDto>): ProjectDto =
        ProjectDto(
            projectId = entity.projectId,
            name = entity.projectName,
            users = entity.users.map { ProjectDto.User(userId = it.userId, role = it.role) },
            ownerId = entity.ownerId,
            recordings = recordings,
        )

    fun mapUserToProjectUser(
        entity: UserEntity,
        pictureUrl: String?,
        role: ProjectEntity.ProjectRole,
    ): ProjectUserDto =
        ProjectUserDto(
            name = entity.name,
            emailAddress = entity.emailAddress,
            userId = entity.userId,
            role = role,
            pictureUrl = pictureUrl,
        )

    fun duplicateEntity(entity: ProjectEntity, recordingIds: List<String>, newUserId: String): ProjectEntity =
        ProjectEntity(
            projectName = generateCopyName(entity.projectName),
            users =
                listOf(
                    ProjectEntity.ProjectUser(
                        userId = newUserId,
                        role = ProjectEntity.ProjectRole.OWNER,
                    )
                ),
            ownerId = newUserId,
            recordingIds = recordingIds,
        )
    private fun generateCopyName(originalName: String): String = "$originalName (copy)"
}
