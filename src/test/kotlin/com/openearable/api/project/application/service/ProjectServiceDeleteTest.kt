package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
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

@DisplayName("ProjectService - Delete Tests")
class ProjectServiceDeleteTest : BaseServiceTest() {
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
    @DisplayName("Should successfully delete a project by owner")
    fun testDeleteProjectSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Delete Me",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)
        every { recordingRepository.findAllById(any()) } returns emptyList()
        every { recordingRepository.deleteAll(emptyList()) } returns Unit
        every { projectRepository.delete(any()) } returns Unit

        // Act
        val result = projectService.deleteProject(projectId, userId)

        // Assert
        result.isRight() shouldBe true
        verify { projectRepository.findById(projectId) }
        verify { projectRepository.delete(any()) }
    }

    @Test
    @DisplayName("Should return error when non-owner tries to delete project")
    fun testDeleteProjectUnauthorizedError() {
        // Arrange
        val ownerId = "owner-" + UUID.randomUUID().toString()
        val hackerId = "hacker-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()

        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Protected Project",
            ownerId = ownerId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)

        // Act
        val result = projectService.deleteProject(projectId, hackerId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(projectId) }
    }

    @Test
    @DisplayName("Should return error when deleting non-existent project")
    fun testDeleteProjectNotFoundError() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val nonExistentProjectId = "non-existent-project-" + UUID.randomUUID().toString()

        every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

        // Act
        val result = projectService.deleteProject(nonExistentProjectId, userId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(nonExistentProjectId) }
    }
}
