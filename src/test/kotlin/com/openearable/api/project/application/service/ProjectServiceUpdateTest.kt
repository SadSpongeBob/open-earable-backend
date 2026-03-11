package com.openearable.api.project.application.service

import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.common.model.util.IdGenerator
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
        val userId = IdGenerator.generateId("usr")
        val projectId = IdGenerator.generateId("prj")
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
        val userId = IdGenerator.generateId("usr")
        val nonExistentProjectId = IdGenerator.generateId("prj")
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
        val ownerId = IdGenerator.generateId("usr")
        val hackerId = IdGenerator.generateId("usr")
        val projectId = IdGenerator.generateId("prj")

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
        val userId = IdGenerator.generateId("usr")
        val projectId = IdGenerator.generateId("prj")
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

    @Test
    @DisplayName("Should allow EDITOR to update project (has write access)")
    fun testUpdateProjectAsEditor() {
        // Arrange
        val ownerId = IdGenerator.generateId("usr")
        val editorId = IdGenerator.generateId("usr")
        val projectId = IdGenerator.generateId("prj")

        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Original Name",
            ownerId = ownerId,
            recordingIds = emptyList(),
            users = listOf(
                ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                ProjectEntity.ProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR),
            )
        )

        val updatedProject = ProjectEntity(
            projectId = projectId,
            projectName = "Editor Updated Name",
            ownerId = ownerId,
            recordingIds = emptyList(),
            users = listOf(
                ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                ProjectEntity.ProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR),
            )
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)
        every { projectRepository.save(any()) } returns updatedProject

        val updateRequest = UpdateProjectRequest(name = "Editor Updated Name")

        // Act
        val result = projectService.updateProject(projectId, updateRequest, editorId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe "Editor Updated Name"
        verify { projectRepository.findById(projectId) }
        verify { projectRepository.save(any()) }
    }

    @Test
    @DisplayName("Should return error when VIEWER tries to update project (no write access)")
    fun testUpdateProjectAsViewerFails() {
        // Arrange
        val ownerId = IdGenerator.generateId("usr")
        val viewerId = IdGenerator.generateId("usr")
        val projectId = IdGenerator.generateId("prj")

        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Original Name",
            ownerId = ownerId,
            recordingIds = emptyList(),
            users = listOf(
                ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                ProjectEntity.ProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER),
            )
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)

        val updateRequest = UpdateProjectRequest(name = "Viewer Attempted Update")

        // Act
        val result = projectService.updateProject(projectId, updateRequest, viewerId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(projectId) }
        verify(exactly = 0) { projectRepository.save(any()) }
    }
}
