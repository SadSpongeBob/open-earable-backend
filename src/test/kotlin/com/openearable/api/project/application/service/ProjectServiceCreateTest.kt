package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.UUID

@DisplayName("ProjectService - Create Tests")
class ProjectServiceCreateTest : BaseServiceTest() {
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

    private fun setupSuccessfulProjectCreationMocks(
        request: CreateProjectRequest,
        userId: String,
        projectId: String = UUID.randomUUID().toString()
    ): ProjectEntity {
        val createdProject = ProjectEntity(
            projectId = projectId,
            projectName = request.name,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findAllByUserId(userId) } returns emptyList()
        every { projectRepository.save(any()) } returns createdProject

        return createdProject
    }

    @Test
    @DisplayName("Should successfully create a new project")
    fun testCreateProjectSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val createRequest = CreateProjectRequest(name = "New Test Project")
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        val projectDto = result.getOrNull()
        projectDto shouldNotBe null
        projectDto?.name shouldBe "New Test Project"
        projectDto?.ownerId shouldBe userId
        projectDto?.projectId?.isNotBlank() shouldBe true
    }

    @Test
    @DisplayName("Should return error when creating project with duplicate name for same user")
    fun testCreateProjectDuplicateNameError() {
        // Arrange
        val projectName = "Duplicate Project"
        val createRequest = CreateProjectRequest(name = projectName)
        val userId = "user-" + UUID.randomUUID().toString()

        val existingProject = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
            projectName = projectName,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findAllByUserId(userId) } returns listOf(existingProject)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should allow same project name for different users")
    fun testCreateProjectSameNameDifferentUsers() {
        // Arrange
        val projectName = "Shared Project Name"
        val createRequest = CreateProjectRequest(name = projectName)
        val userId1 = "user-" + UUID.randomUUID().toString()
        val userId2 = "user-" + UUID.randomUUID().toString()

        setupSuccessfulProjectCreationMocks(createRequest, userId1)
        setupSuccessfulProjectCreationMocks(createRequest, userId2)

        // Act
        val result1 = projectService.createProject(createRequest, userId1)
        val result2 = projectService.createProject(createRequest, userId2)

        // Assert
        result1.isRight() shouldBe true
        result2.isRight() shouldBe true
    }

    @Test
    @DisplayName("Should return error when creating project with blank name")
    fun testCreateProjectBlankNameError() {
        // Arrange
        val createRequest = CreateProjectRequest(name = "")
        val userId = "user-" + UUID.randomUUID().toString()

        every { projectRepository.findAllByUserId(userId) } returns emptyList()
        every { projectRepository.save(any()) } throws IllegalArgumentException("Project name cannot be blank")

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should successfully create project with auto-generated ID")
    fun testCreateProjectGeneratesUniqueId() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val createRequest1 = CreateProjectRequest(name = faker.name.lastName())
        val createRequest2 = CreateProjectRequest(name = faker.name.lastName())

        setupSuccessfulProjectCreationMocks(createRequest1, userId, UUID.randomUUID().toString())
        setupSuccessfulProjectCreationMocks(createRequest2, userId, UUID.randomUUID().toString())

        // Act
        val result1 = projectService.createProject(createRequest1, userId)
        val result2 = projectService.createProject(createRequest2, userId)

        // Assert
        val projectId1 = result1.getOrNull()?.projectId!!
        val projectId2 = result2.getOrNull()?.projectId!!
        projectId1 shouldNotBe projectId2
    }

    @Test
    @DisplayName("Should set owner to requesting user on project creation")
    fun testCreateProjectSetsCorrectOwner() {
        // Arrange
        val userId = "specific-user-" + UUID.randomUUID().toString()
        val createRequest = CreateProjectRequest(name = faker.name.lastName())
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.ownerId shouldBe userId
    }

    @Test
    @DisplayName("Should handle special characters in project name")
    fun testCreateProjectWithSpecialCharacterName() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val specialName = "Project!@#$%^&*()"
        val createRequest = CreateProjectRequest(name = specialName)
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe specialName
    }

    @Test
    @DisplayName("Should handle very long project names")
    fun testCreateProjectWithLongName() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val longName = "A".repeat(100) + " Project"
        val createRequest = CreateProjectRequest(name = longName)
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe longName
    }

    @Test
    @DisplayName("Should initialize project with owner in users list")
    fun testCreateProjectInitializesOwnerInUsersList() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val createRequest = CreateProjectRequest(name = faker.name.firstName())
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        val project = result.getOrNull()
        project?.users?.size shouldBe 1
        project?.users?.get(0)?.userId shouldBe userId
    }
}
