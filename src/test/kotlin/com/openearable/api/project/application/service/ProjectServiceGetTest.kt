package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.UUID

@DisplayName("ProjectService - Get Tests")
class ProjectServiceGetTest : BaseServiceTest() {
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
    @DisplayName("Should successfully retrieve all projects for a user")
    fun testGetAllProjectsSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val project1 = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
            projectName = "Project 1",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val project2 = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
            projectName = "Project 2",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val project3 = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
            projectName = "Project 3",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findAllByUserId(userId) } returns listOf(project1, project2, project3)

        // Act
        val result = projectService.getAllProjects(userId)

        // Assert
        result.isRight() shouldBe true
        val projects = result.getOrNull()
        projects shouldNotBe null
        projects?.size shouldBe 3

        // Verify repository was called
        verify { projectRepository.findAllByUserId(userId) }
    }

    @Test
    @DisplayName("Should return empty list when user has no projects")
    fun testGetAllProjectsEmptyList() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        every { projectRepository.findAllByUserId(userId) } returns emptyList()

        // Act
        val result = projectService.getAllProjects(userId)

        // Assert
        result.isRight() shouldBe true
        val projects = result.getOrNull()
        projects?.size shouldBe 0
        verify { projectRepository.findAllByUserId(userId) }
    }

    @Test
    @DisplayName("Should successfully retrieve a specific project by ID")
    fun testGetProjectByIdSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Retrieve Test Project",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)
        every { recordingRepository.findAllById(any()) } returns emptyList()

        // Act
        val result = projectService.getProject(projectId)

        // Assert
        result.isRight() shouldBe true
        val retrievedProject = result.getOrNull()
        retrievedProject shouldNotBe null
        retrievedProject?.projectId shouldBe projectId
        retrievedProject?.name shouldBe "Retrieve Test Project"
        verify { projectRepository.findById(projectId) }
    }

    @Test
    @DisplayName("Should return error when retrieving non-existent project")
    fun testGetProjectNotFoundError() {
        // Arrange
        val nonExistentProjectId = "non-existent-project-" + UUID.randomUUID().toString()
        every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

        // Act
        val result = projectService.getProject(nonExistentProjectId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(nonExistentProjectId) }
    }
}
