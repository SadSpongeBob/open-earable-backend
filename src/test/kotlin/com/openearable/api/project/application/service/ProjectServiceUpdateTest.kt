package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.UUID

@DisplayName("ProjectService - Update Tests")
class ProjectServiceUpdateTest : BaseServiceTest() {
    private val projectRepository = mockk<ProjectRepository>()
    private val recordingRepository = mockk<RecordingRepository>()
    private val storageClient = mockk<StorageClient>()
    private val userRepository = mockk<UserRepository>()

    private val projectService = ProjectService(
        projectRepository = projectRepository,
        recordingRepository = recordingRepository,
        storageClient = storageClient,
        userRepository = userRepository,
    )

    @Test
    @DisplayName("Should successfully update project name")
    fun testUpdateProjectSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val originalProject = ProjectEntity(
            projectId = projectId,
            projectName = "Original Name",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val updatedProject = ProjectEntity(
            projectId = projectId,
            projectName = "Updated Name",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(originalProject)
        every { projectRepository.save(any()) } returns updatedProject

        val updateRequest = UpdateProjectRequest(name = "Updated Name")

        // Act
        val result = projectService.updateProject(projectId, updateRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe "Updated Name"
        verify { projectRepository.findById(projectId) }
        verify { projectRepository.save(any()) }
    }

    @Test
    @DisplayName("Should return error when updating non-existent project")
    fun testUpdateProjectNotFoundError() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val nonExistentProjectId = "non-existent-project-" + UUID.randomUUID().toString()
        val updateRequest = UpdateProjectRequest(name = "New Name")

        every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

        // Act
        val result = projectService.updateProject(nonExistentProjectId, updateRequest, userId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(nonExistentProjectId) }
    }

    @Test
    @DisplayName("Should return error when non-owner tries to update project")
    fun testUpdateProjectUnauthorizedError() {
        // Arrange
        val ownerId = "owner-" + UUID.randomUUID().toString()
        val hackerId = "hacker-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()

        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Owner Only Project",
            ownerId = ownerId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)

        val updateRequest = UpdateProjectRequest(name = "Hacker Name")

        // Act
        val result = projectService.updateProject(projectId, updateRequest, hackerId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(projectId) }
    }

    @Test
    @DisplayName("Should successfully update project to new name")
    fun testUpdateProjectChangesName() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val oldName = faker.name.firstName()
        val newName = faker.name.lastName()

        val originalProject = ProjectEntity(
            projectId = projectId,
            projectName = oldName,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        val updatedProject = ProjectEntity(
            projectId = projectId,
            projectName = newName,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(originalProject)
        every { projectRepository.save(any()) } returns updatedProject

        val updateRequest = UpdateProjectRequest(name = newName)

        // Act
        val result = projectService.updateProject(projectId, updateRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe newName
    }
}
