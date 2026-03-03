package com.openearable.api.common.factory

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.model.entity.ProjectEntity

object ProjectFactory {
    fun createProjectEntity(
        projectId: String = IdGenerator.generateId("prj"),
        ownerId: String = IdGenerator.generateId("usr"),
        recordingIds: List<String> =
            listOf(IdGenerator.generateId("rcd"), IdGenerator.generateId("rcd")),
    ) =
        ProjectEntity(
            projectId = projectId,
            projectName = faker.gameOfThrones.toString(),
            users =
                listOf(
                    createProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    createProjectUser(),
                    createProjectUser(),
                ),
            ownerId = ownerId,
            recordingIds = recordingIds,
        )

    fun createProjectUser(
        userId: String = IdGenerator.generateId("usr"),
        role: ProjectEntity.ProjectRole = ProjectEntity.ProjectRole.VIEWER,
    ) = ProjectEntity.ProjectUser(userId = userId, role = role)
}
