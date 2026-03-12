package com.openearable.api.factories

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.model.entity.ProjectEntity

object ProjectFactory {
    fun createProjectEntity(
        projectId: String = IdGenerator.generateId("prj"),
        projectName: String = faker.company.industry(),
        ownerId: String = IdGenerator.generateId("usr"),
        recordingIds: List<String> =
            listOf(IdGenerator.generateId("rcd"), IdGenerator.generateId("rcd")),
        users: List<ProjectEntity.ProjectUser> = listOf(createProjectUser(), createProjectUser()),
    ) =
        ProjectEntity(
            projectId = projectId,
            projectName = projectName,
            users =
                listOf(createProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER))
                    .plus(users),
            ownerId = ownerId,
            recordingIds = recordingIds,
        )

    fun createProjectUser(
        userId: String = IdGenerator.generateId("usr"),
        role: ProjectEntity.ProjectRole = ProjectEntity.ProjectRole.VIEWER,
    ) = ProjectEntity.ProjectUser(userId = userId, role = role)
}
